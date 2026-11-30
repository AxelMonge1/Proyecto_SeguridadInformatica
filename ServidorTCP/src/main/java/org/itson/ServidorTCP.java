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
import org.mindrot.jbcrypt.BCrypt;

public class ServidorTCP {
    private final int puerto;
    private final int maxConexiones;
    private static final AtomicInteger conexionesActivas = new AtomicInteger(0);
    private static final Set<String> usuariosConectados = ConcurrentHashMap.newKeySet();

    public ServidorTCP(int puerto, int maxConexiones) {
        this.puerto = puerto;
        this.maxConexiones = maxConexiones;
    }

    public static void main(String[] args) {
        ConexionBD.inicializarBaseDatos();
        ServidorTCP servidor = new ServidorTCP(5000, 1);
        servidor.iniciar();
    }

    public void iniciar() {
        System.setProperty("javax.net.ssl.keyStore", ConexionBD.getPropiedad("ssl.keystore"));
        System.setProperty("javax.net.ssl.keyStorePassword", ConexionBD.getPropiedad("ssl.keystore.password"));
        SSLServerSocketFactory sslFactory = (SSLServerSocketFactory) SSLServerSocketFactory.getDefault();
        try (SSLServerSocket serverSocket = (SSLServerSocket) sslFactory.createServerSocket(puerto)) {
            serverSocket.setEnabledProtocols(new String[]{"TLSv1.3", "TLSv1.2"});
            System.out.println("Servidor TCP seguro (TLS) iniciado en el puerto " + puerto + "...");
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

    public static String validarLogin(String nombre, String contraseniaPlana) {
        String sql = "SELECT contrasenia, es_admin FROM usuarios WHERE BINARY nombre = ?";
        try (Connection conn = ConexionBD.obtenerConexion();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, nombre);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    String hashGuardado = rs.getString("contrasenia");
                    if (BCrypt.checkpw(contraseniaPlana, hashGuardado)) {
                        if (!usuariosConectados.add(nombre)) {
                            return "Este usuario ya tiene una sesión activa";
                        }
                        boolean esAdmin = rs.getBoolean("es_admin");
                        return esAdmin ? "OK_ADMIN" : "OK_USER";
                    }
                }
            }
        } catch (SQLException e) {
            System.err.println("Error al consultar MySQL: " + e.getMessage());
            return "Error interno en el servidor de base de datos";
        }

        return "Usuario o contraseña incorrectos";
    }

    public static void liberarUsuario(String nombre) {
        if (nombre != null) {
            usuariosConectados.remove(nombre);
        }
    }
}