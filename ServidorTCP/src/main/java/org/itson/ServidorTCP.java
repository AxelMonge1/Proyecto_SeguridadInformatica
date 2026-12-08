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
                     "INNER JOIN padron p ON e.id = p.eleccion_id AND p.usuario_id = ? " +
                     "WHERE e.estado = 'ABIERTA'";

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
        String sql = "SELECT id, nombre, propuesta FROM candidatos WHERE eleccion_id = ? LIMIT 4";
        StringBuilder sb = new StringBuilder();
        try (Connection conn = ConexionBD.obtenerConexion();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, Integer.parseInt(idEleccionStr));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    if (sb.length() > 0) sb.append("#");
                    sb.append(rs.getInt("id")).append(";")
                      .append(limpiarTexto(rs.getString("nombre"))).append(";")
                      .append(limpiarTexto(rs.getString("propuesta")));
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
                        if (!rs.next() || !"ABIERTA".equalsIgnoreCase(rs.getString("estado"))) {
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