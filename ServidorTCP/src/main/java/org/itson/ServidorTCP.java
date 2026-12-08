package org.itson;

import java.io.IOException;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.text.SimpleDateFormat;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import javax.net.ssl.SSLServerSocket;
import javax.net.ssl.SSLServerSocketFactory;
import org.itson.DBConection.ConexionBD;
import org.mindrot.jbcrypt.BCrypt;

public class ServidorTCP {
    private final int puerto;
    private final int maxConexiones;
    private static final AtomicInteger conexionesActivas = new AtomicInteger(0);
    private static final Set<String> usuariosConectados = ConcurrentHashMap.newKeySet();
    private static final int MAX_INTENTOS_FALLIDOS = 3;
    private static final long TIEMPO_BLOQUEO_MS = 3 * 60 * 1000L; // 3 minutos
    private static final ConcurrentHashMap<String, EstadoBloqueo> registroIntentos = new ConcurrentHashMap<>();
    private static final String HASH_GENESIS = "0000000000000000000000000000000000000000000000000000000000000000";
    private static final String ESTADO_CREADA = "CREADA";
    private static final String ESTADO_FINALIZADA = "FINALIZADA";
    private static final String ESTADOS_VOTABLES = "'CREADA', 'ABIERTA'";
    private static final int MAX_CANDIDATOS = 4; // FrmVotarCandidatos muestra 4 espacios

    private static class EstadoBloqueo {
        int intentosFallidos = 0;
        long bloqueadoHasta = 0L;
    }

    public ServidorTCP(int puerto, int maxConexiones) {
        this.puerto = puerto;
        this.maxConexiones = maxConexiones;
    }

    public static void main(String[] args) {
        ConexionBD.inicializarBaseDatos();
        ServidorTCP servidor = new ServidorTCP(5000, 10);
        servidor.iniciar();
    }

    public void iniciar() {
        System.setProperty("javax.net.ssl.keyStore", ConexionBD.getPropiedad("ssl.keystore"));
        System.setProperty("javax.net.ssl.keyStorePassword", ConexionBD.getPropiedad("ssl.keystore.password"));
        SSLServerSocketFactory sslFactory = (SSLServerSocketFactory) SSLServerSocketFactory.getDefault();
        try (SSLServerSocket serverSocket = (SSLServerSocket) sslFactory.createServerSocket(puerto)) {
            serverSocket.setEnabledProtocols(new String[]{"TLSv1.3", "TLSv1.2"});
            System.out.println("Servidor TCP seguro (TLS) iniciado en puerto " + puerto + " (Máx. conexiones: " + maxConexiones + ")...");
            while (true) {
                Socket socketCliente = serverSocket.accept();
                if (conexionesActivas.get() >= maxConexiones) {
                    socketCliente.close();
                    continue;
                }
                conexionesActivas.incrementAndGet();
                ManejadorCliente manejador = new ManejadorCliente(socketCliente, conexionesActivas, maxConexiones);
                new Thread(manejador).start();
            }
        } catch (IOException e) {
            System.err.println("Error en el servidor TLS: " + e.getMessage());
        }
    }

    public static String validarLogin(String correo, String contraseniaPlana) {
        if (correo == null || correo.isBlank() || contraseniaPlana == null || contraseniaPlana.isBlank()) {
            return "Debe ingresar correo y contraseña";
        }
        String claveCorreo = correo.trim().toLowerCase();
        long ahora = System.currentTimeMillis();
        EstadoBloqueo estado = registroIntentos.computeIfAbsent(claveCorreo, k -> new EstadoBloqueo());
        synchronized (estado) {
            if (estado.bloqueadoHasta > ahora) {
                long segundosRestantes = (estado.bloqueadoHasta - ahora) / 1000 + 1;
                return "Cuenta bloqueada temporalmente por seguridad. Intente en " + segundosRestantes + " segundos";
            }
            if (estado.bloqueadoHasta > 0 && estado.bloqueadoHasta <= ahora) {
                estado.intentosFallidos = 0;
                estado.bloqueadoHasta = 0L;
            }
        }

        // Columnas exactas de ConexionBD: id, nombre, contrasenia, es_admin
        String sql = "SELECT id, nombre, contrasenia, es_admin FROM usuarios WHERE correo = ?";
        try (Connection conn = ConexionBD.obtenerConexion();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, claveCorreo);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    String hashGuardado = rs.getString("contrasenia");
                    if (BCrypt.checkpw(contraseniaPlana, hashGuardado)) {
                        registroIntentos.remove(claveCorreo);
                        if (!usuariosConectados.add(claveCorreo)) {
                            return "Este usuario ya tiene una sesión activa";
                        }
                        int idUsuario = rs.getInt("id");
                        String nombre = rs.getString("nombre");
                        if (nombre == null || nombre.isBlank()) {
                            nombre = claveCorreo;
                        }
                        boolean esAdmin = rs.getBoolean("es_admin");
                        registrarAuditoria(conn, "LOGIN_EXITOSO", claveCorreo, "Inicio de sesión correcto");
                        return (esAdmin ? "OK_ADMIN" : "OK_USER") + "|" + idUsuario + "|" + nombre;
                    }
                }
            }
            registrarAuditoria(conn, "LOGIN_FALLIDO", claveCorreo, "Credenciales inválidas");
        } catch (SQLException e) {
            System.err.println("Error al consultar MySQL: " + e.getMessage());
            return "Error interno en el servidor";
        }

        synchronized (estado) {
            estado.intentosFallidos++;
            if (estado.intentosFallidos >= MAX_INTENTOS_FALLIDOS) {
                estado.bloqueadoHasta = System.currentTimeMillis() + TIEMPO_BLOQUEO_MS;
                return "Demasiados intentos fallidos. Cuenta bloqueada por 3 minutos";
            }
            int restantes = MAX_INTENTOS_FALLIDOS - estado.intentosFallidos;
            return "Correo o contraseña incorrectos (Intentos restantes: " + restantes + ")";
        }
    }

    public static void liberarUsuario(String correo) {
        if (correo != null) {
            usuariosConectados.remove(correo.trim().toLowerCase());
        }
    }

    // --- CONSULTAS Y TRANSACCIONES DE VOTACIÓN ---

    public static String obtenerEleccionesUsuario(int idUsuario) {
        // Muestra elecciones ABIERTAS donde el usuario está empadronado y su estado en padron.ya_voto
        String sql = "SELECT e.id, e.titulo, e.descripcion, " +
                     "CASE WHEN p.ya_voto = TRUE THEN 'Votado' ELSE 'Disponible' END AS estado_voto " +
                     "FROM elecciones e " +
                     "LEFT JOIN padron p ON e.id = p.eleccion_id AND p.usuario_id = ? " +
                     "WHERE e.estado IN (" + ESTADOS_VOTABLES + ") " +
                     "ORDER BY e.fecha_creacion DESC";

        StringBuilder sb = new StringBuilder();
        try (Connection conn = ConexionBD.obtenerConexion();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, idUsuario);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    if (sb.length() > 0) sb.append("#");
                    sb.append(rs.getInt("id")).append(";")
                      .append(limpiarTexto(rs.getString("titulo"))).append(";")
                      .append(limpiarTexto(rs.getString("descripcion"))).append(";")
                      .append(rs.getString("estado_voto"));
                }
            }
        } catch (SQLException e) {
            System.err.println("Error al obtener elecciones del usuario: " + e.getMessage());
            return "ELECCIONES_USUARIO|VACIO";
        }

        return sb.length() == 0 ? "ELECCIONES_USUARIO|VACIO" : "ELECCIONES_USUARIO|" + sb;
    }

    public static String obtenerCandidatos(String idEleccionStr) {
        // La tabla candidatos tiene: id, eleccion_id, nombre, propuesta
        String sql = "SELECT id, nombre, apellido_paterno, apellido_materno, partido " +
                     "FROM candidatos WHERE eleccion_id = ? ORDER BY id LIMIT " + MAX_CANDIDATOS;
        StringBuilder sb = new StringBuilder();
        try (Connection conn = ConexionBD.obtenerConexion();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, Integer.parseInt(idEleccionStr));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    if (sb.length() > 0) sb.append("#");
                    String nombreCompleto = unirNombre(rs.getString("nombre"),
                            rs.getString("apellido_paterno"), rs.getString("apellido_materno"));
                    sb.append(rs.getInt("id")).append(";")
                      .append(limpiarTexto(nombreCompleto)).append(";")
                      .append(limpiarTexto(rs.getString("partido")));
                }
            }
        } catch (SQLException | NumberFormatException e) {
            System.err.println("Error al obtener candidatos: " + e.getMessage());
            return "CANDIDATOS|VACIO";
        }

        return sb.length() == 0 ? "CANDIDATOS|VACIO" : "CANDIDATOS|" + sb;
    }

    public static String emitirVoto(int idUsuario, String correoUsuario, String idEleccionStr, String idCandidatoStr) {
        int idEleccion;
        int idCandidato;
        try {
            idEleccion = Integer.parseInt(idEleccionStr);
            idCandidato = Integer.parseInt(idCandidatoStr);
        } catch (NumberFormatException e) {
            return "VOTO_ERROR:Identificadores de votación inválidos.";
        }

        String sqlEleccion = "SELECT estado FROM elecciones WHERE id = ?";
        String sqlCandidato = "SELECT 1 FROM candidatos WHERE id = ? AND eleccion_id = ?";
        String sqlAltaPadron = "INSERT IGNORE INTO padron (eleccion_id, usuario_id, ya_voto) VALUES (?, ?, FALSE)";
        String sqlPadron = "SELECT id, ya_voto FROM padron WHERE eleccion_id = ? AND usuario_id = ? FOR UPDATE";
        String sqlActualizarPadron = "UPDATE padron SET ya_voto = TRUE WHERE id = ?";
        String sqlUltimoHash = "SELECT hash_actual FROM votos WHERE eleccion_id = ? ORDER BY id DESC LIMIT 1 FOR UPDATE";
        String sqlInsertarVoto = "INSERT INTO votos (eleccion_id, candidato_id, fecha_hora, hash_anterior, hash_actual) VALUES (?, ?, ?, ?, ?)";

        try (Connection conn = ConexionBD.obtenerConexion()) {
            conn.setAutoCommit(false);
            try {
                // 1. Verificar que la elección esté ABIERTA
                try (PreparedStatement psElec = conn.prepareStatement(sqlEleccion)) {
                    psElec.setInt(1, idEleccion);
                    try (ResultSet rs = psElec.executeQuery()) {
                        if (!rs.next() || !esEstadoVotable(rs.getString("estado"))) {
                            conn.rollback();
                            return "VOTO_ERROR:Esta elección no está abierta para votación.";
                        }
                    }
                }

                // 2. Verificar que el candidato pertenezca a esta elección
                try (PreparedStatement psCand = conn.prepareStatement(sqlCandidato)) {
                    psCand.setInt(1, idCandidato);
                    psCand.setInt(2, idEleccion);
                    try (ResultSet rs = psCand.executeQuery()) {
                        if (!rs.next()) {
                            conn.rollback();
                            return "VOTO_ERROR:El candidato seleccionado no pertenece a esta elección.";
                        }
                    }
                }

                // 3. Verificar padrón y bloquear fila para evitar doble voto concurrente
                try (PreparedStatement psAlta = conn.prepareStatement(sqlAltaPadron)) {
                    psAlta.setInt(1, idEleccion);
                    psAlta.setInt(2, idUsuario);
                    psAlta.executeUpdate();
                }
                int idPadron;
                try (PreparedStatement psPadron = conn.prepareStatement(sqlPadron)) {
                    psPadron.setInt(1, idEleccion);
                    psPadron.setInt(2, idUsuario);
                    try (ResultSet rs = psPadron.executeQuery()) {
                        if (!rs.next()) {
                            conn.rollback();
                            return "VOTO_ERROR:No estás registrado en el padrón de esta elección.";
                        }
                        if (rs.getBoolean("ya_voto")) {
                            conn.rollback();
                            return "VOTO_ERROR:Ya emitiste tu voto en esta elección.";
                        }
                        idPadron = rs.getInt("id");
                    }
                }

                // 4. Obtener el último hash de la cadena en esta elección
                String hashAnterior = HASH_GENESIS;
                try (PreparedStatement psHash = conn.prepareStatement(sqlUltimoHash)) {
                    psHash.setInt(1, idEleccion);
                    try (ResultSet rs = psHash.executeQuery()) {
                        if (rs.next()) {
                            hashAnterior = rs.getString("hash_actual");
                        }
                    }
                }

                // 5. Marcar participación en padron (sin ligar el candidato al usuario)
                try (PreparedStatement psUpdPadron = conn.prepareStatement(sqlActualizarPadron)) {
                    psUpdPadron.setInt(1, idPadron);
                    psUpdPadron.executeUpdate();
                }

                // 6. Calcular SHA-256 y registrar voto anónimo encadenado
                Timestamp ahora = new Timestamp(System.currentTimeMillis());
                String datosHash = idEleccion + "|" + idCandidato + "|" + ahora.getTime() + "|" + hashAnterior;
                String hashActual = calcularSHA256(datosHash);

                try (PreparedStatement psVoto = conn.prepareStatement(sqlInsertarVoto)) {
                    psVoto.setInt(1, idEleccion);
                    psVoto.setInt(2, idCandidato);
                    psVoto.setTimestamp(3, ahora);
                    psVoto.setString(4, hashAnterior);
                    psVoto.setString(5, hashActual);
                    psVoto.executeUpdate();
                }

                // 7. Registrar bitácora sin revelar el candidato elegido
                registrarAuditoria(conn, "VOTO_EMITIDO", correoUsuario,
                        "Voto registrado en elección ID " + idEleccion);

                conn.commit();
                return "VOTO_OK|Tu voto ha sido registrado exitosamente de forma anónima.";

            } catch (Exception ex) {
                conn.rollback();
                throw ex;
            }
        } catch (Exception e) {
            System.err.println("Error al registrar voto: " + e.getMessage());
            return "VOTO_ERROR:Error interno al registrar el voto.";
        }
    }

    private static void registrarAuditoria(Connection conn, String tipoEvento, String correo, String detalle) {
        String sql = "INSERT INTO auditoria (tipo_evento, usuario_correo, detalle) VALUES (?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, tipoEvento);
            ps.setString(2, correo);
            ps.setString(3, detalle);
            ps.executeUpdate();
        } catch (SQLException e) {
            System.err.println("No se pudo escribir en auditoria: " + e.getMessage());
        }
    }
    
    // --- OPERACIONES DE ADMINISTRADOR ---

    /** Registra una elección con estado 'CREADA' y la fecha/hora actual como fecha de creación. */
    public static String registrarEleccion(String correoAdmin, String titulo) {
        if (titulo == null || titulo.isBlank()) {
            return "ADMIN_ERROR:El nombre de la elección no puede estar vacío.";
        }
        String sql = "INSERT INTO elecciones (titulo, descripcion, estado, fecha_creacion) VALUES (?, ?, ?, ?)";
        try (Connection conn = ConexionBD.obtenerConexion();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, titulo.trim());
            ps.setString(2, "");
            ps.setString(3, ESTADO_CREADA);
            ps.setTimestamp(4, new Timestamp(System.currentTimeMillis()));
            ps.executeUpdate();
            registrarAuditoria(conn, "ELECCION_CREADA", correoAdmin, "Elección creada: " + titulo.trim());
            return "ADMIN_OK|Elección \"" + limpiarTexto(titulo.trim()) + "\" creada correctamente.";
        } catch (SQLException e) {
            System.err.println("No se pudo registrar la elección: " + e.getMessage());
            return "ADMIN_ERROR:No se pudo registrar la elección.";
        }
    }

    /** Registra un candidato ligado a la elección indicada (candidatos.eleccion_id). */
    public static String registrarCandidato(String correoAdmin, String nombres, String apellidoPaterno,
                                            String apellidoMaterno, String partido, String idEleccionStr) {
        if (nombres.isBlank() || apellidoPaterno.isBlank() || partido.isBlank()) {
            return "Nombre, apellido paterno y partido son obligatorios.";
        }
        int idEleccion;
        try {
            idEleccion = Integer.parseInt(idEleccionStr);
        } catch (NumberFormatException e) {
            return "Elección inválida.";
        }
        String sqlEleccion = "SELECT estado FROM elecciones WHERE id = ? FOR UPDATE";
        String sqlConteo = "SELECT COUNT(*) FROM candidatos WHERE eleccion_id = ?";
        String sqlInsert = "INSERT INTO candidatos (nombre, apellido_paterno, apellido_materno, partido, eleccion_id) VALUES (?, ?, ?, ?, ?)";
        try (Connection conn = ConexionBD.obtenerConexion()) {
            conn.setAutoCommit(false);
            try {
                try (PreparedStatement ps = conn.prepareStatement(sqlEleccion)) {
                    ps.setInt(1, idEleccion);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) {
                            conn.rollback();
                            return "ADMIN_ERROR:La elección seleccionada no existe.";
                        }
                        if (!esEstadoVotable(rs.getString("estado"))) {
                            conn.rollback();
                            return "ADMIN_ERROR:No se pueden agregar candidatos a una elección finalizada.";
                        }
                    }
                }
                try (PreparedStatement ps = conn.prepareStatement(sqlConteo)) {
                    ps.setInt(1, idEleccion);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next() && rs.getInt(1) >= MAX_CANDIDATOS) {
                            conn.rollback();
                            return "ADMIN_ERROR:La elección ya tiene el máximo de " + MAX_CANDIDATOS + " candidatos.";
                        }
                    }
                }
                try (PreparedStatement ps = conn.prepareStatement(sqlInsert)) {
                    ps.setString(1, nombres.trim());
                    ps.setString(2, apellidoPaterno.trim());
                    ps.setString(3, apellidoMaterno.trim());
                    ps.setString(4, partido.trim());
                    ps.setInt(5, idEleccion);
                    ps.executeUpdate();
                }
                String nombreCompleto = unirNombre(nombres, apellidoPaterno, apellidoMaterno);
                registrarAuditoria(conn, "CANDIDATO_AGREGADO", correoAdmin,
                        "Candidato " + nombreCompleto + " agregado a elección ID " + idEleccion);
                conn.commit();
                return "ADMIN_OK|Candidato " + limpiarTexto(nombreCompleto) + " agregado correctamente.";
            } catch (SQLException ex) {
                conn.rollback();
                throw ex;
            }
        } catch (SQLException e) {
            System.err.println("No se pudo agregar al candidato: " + e.getMessage());
            return "ADMIN_ERROR:No se pudo agregar al candidato.";
        }
    }

    /** Lista todas las elecciones: id;titulo;estado;fecha_creacion;fecha_cierre */
    public static String listarEleccionesAdmin() {
        String sql = "SELECT id, titulo, estado, fecha_creacion, fecha_cierre FROM elecciones ORDER BY id";
        StringBuilder sb = new StringBuilder();
        try (Connection conn = ConexionBD.obtenerConexion();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                if (sb.length() > 0) sb.append("#");
                sb.append(rs.getInt("id")).append(";")
                  .append(limpiarTexto(rs.getString("titulo"))).append(";")
                  .append(limpiarTexto(rs.getString("estado"))).append(";")
                  .append(formatearFecha(rs.getTimestamp("fecha_creacion"))).append(";")
                  .append(formatearFecha(rs.getTimestamp("fecha_cierre")));
            }
        } catch (SQLException e) {
            System.err.println("Error al listar elecciones: " + e.getMessage());
            return "ADMIN_ERROR:No se pudieron cargar las elecciones.";
        }
        return sb.length() == 0 ? "ELECCIONES_ADMIN|VACIO" : "ELECCIONES_ADMIN|" + sb;
    }

    /** Cambia el estado de la elección a 'FINALIZADA' y guarda la fecha de cierre. */
    public static String finalizarEleccion(String correoAdmin, String idEleccionStr) {
        int idEleccion;
        try {
            idEleccion = Integer.parseInt(idEleccionStr);
        } catch (NumberFormatException e) {
            return "ADMIN_ERROR:Elección inválida.";
        }
        String sql = "UPDATE elecciones SET estado = ?, fecha_cierre = ? WHERE id = ? AND estado <> ?";
        try (Connection conn = ConexionBD.obtenerConexion();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, ESTADO_FINALIZADA);
            ps.setTimestamp(2, new Timestamp(System.currentTimeMillis()));
            ps.setInt(3, idEleccion);
            ps.setString(4, ESTADO_FINALIZADA);
            if (ps.executeUpdate() == 0) {
                return "ADMIN_ERROR:La elección no existe o ya estaba finalizada.";
            }
            registrarAuditoria(conn, "ELECCION_FINALIZADA", correoAdmin, "Elección ID " + idEleccion + " finalizada");
            return "ADMIN_OK|La elección fue finalizada correctamente.";
        } catch (SQLException e) {
            System.err.println("Error al finalizar elección: " + e.getMessage());
            return "ADMIN_ERROR:No se pudo finalizar la elección.";
        }
    }

    /** Candidatos de una elección para el administrador: nombre;apellido_paterno;apellido_materno */
    public static String obtenerCandidatosAdmin(String idEleccionStr) {
        String sql = "SELECT nombre, apellido_paterno, apellido_materno FROM candidatos WHERE eleccion_id = ? ORDER BY id";
        StringBuilder sb = new StringBuilder();
        try (Connection conn = ConexionBD.obtenerConexion();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, Integer.parseInt(idEleccionStr));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    if (sb.length() > 0) sb.append("#");
                    sb.append(limpiarTexto(rs.getString("nombre"))).append(";")
                      .append(limpiarTexto(rs.getString("apellido_paterno"))).append(";")
                      .append(limpiarTexto(rs.getString("apellido_materno")));
                }
            }
        } catch (SQLException | NumberFormatException e) {
            System.err.println("Error al obtener candidatos (admin): " + e.getMessage());
            return "CANDIDATOS_ADMIN|VACIO";
        }
        return sb.length() == 0 ? "CANDIDATOS_ADMIN|VACIO" : "CANDIDATOS_ADMIN|" + sb;
    }

    private static boolean esEstadoVotable(String estado) {
        return ESTADO_CREADA.equalsIgnoreCase(estado) || "ABIERTA".equalsIgnoreCase(estado);
    }

    private static String unirNombre(String nombre, String apellidoPaterno, String apellidoMaterno) {
        StringBuilder sb = new StringBuilder();
        for (String parte : new String[]{nombre, apellidoPaterno, apellidoMaterno}) {
            if (parte != null && !parte.isBlank()) {
                if (sb.length() > 0) sb.append(" ");
                sb.append(parte.trim());
            }
        }
        return sb.toString();
    }

    private static String formatearFecha(Timestamp ts) {
        return ts == null ? "-" : new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(ts);
    }
    private static String calcularSHA256(String entrada) throws NoSuchAlgorithmException {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        byte[] hashBytes = digest.digest(entrada.getBytes(StandardCharsets.UTF_8));
        StringBuilder hex = new StringBuilder(64);
        for (byte b : hashBytes) {
            hex.append(String.format("%02x", b));
        }
        return hex.toString();
    }

    private static String limpiarTexto(String texto) {
        if (texto == null) return "";
        return texto.replace(";", ",").replace("#", "").replace("|", "");
    }
}