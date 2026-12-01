package org.itson;

import java.io.IOException;
import java.net.Socket;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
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
    private static final long TIEMPO_BLOQUEO_MS = 3 * 60 * 1000L; //3 minutos
    private static final ConcurrentHashMap<String, EstadoBloqueo> registroIntentos = new ConcurrentHashMap<>();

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
        String sql = "SELECT contrasenia, es_admin FROM usuarios WHERE correo = ?";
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
                        boolean esAdmin = rs.getBoolean("es_admin");
                        return esAdmin ? "OK_ADMIN" : "OK_USER";
                    }
                }
            }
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
}