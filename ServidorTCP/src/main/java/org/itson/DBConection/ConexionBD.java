package org.itson;

import java.io.IOException;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.Properties;
import org.mindrot.jbcrypt.BCrypt;

public class ConexionBD {
    private static final Properties props = new Properties();

    static {
        try (InputStream input = ConexionBD.class.getClassLoader().getResourceAsStream("db.properties")) {
            if (input == null) {
                throw new RuntimeException("No se encontró el archivo db.properties.");
            }
            props.load(input);
        } catch (IOException e) {
            throw new RuntimeException("Error al leer db.properties: " + e.getMessage(), e);
        }
    }

    public static String getPropiedad(String clave) {
        return props.getProperty(clave);
    }

    public static void inicializarBaseDatos() {
        String urlSinBD = props.getProperty("db.host") + props.getProperty("db.parametros");
        String nombreBD = props.getProperty("db.nombre");
        String usuario = props.getProperty("db.usuario");
        String password = props.getProperty("db.password");
        try (Connection conn = DriverManager.getConnection(urlSinBD, usuario, password);
             Statement stmt = conn.createStatement()) {
            stmt.executeUpdate("CREATE DATABASE IF NOT EXISTS " + nombreBD);
            stmt.executeUpdate("USE " + nombreBD);
            String sqlTabla = "CREATE TABLE IF NOT EXISTS usuarios (" +
                    "id INT AUTO_INCREMENT PRIMARY KEY, " +
                    "nombre VARCHAR(15) NOT NULL UNIQUE, " +
                    "contrasenia VARCHAR(60) NOT NULL, " +
                    "es_admin BOOLEAN NOT NULL DEFAULT FALSE)";
            stmt.executeUpdate(sqlTabla);
            cargarUsuariosIniciales(conn);
        } catch (SQLException e) {
            System.err.println("Error al inicializar MySQL: " + e.getMessage());
        }
    }

    private static void cargarUsuariosIniciales(Connection conn) throws SQLException {
        String seed = props.getProperty("seed.usuarios");
        if (seed == null || seed.isBlank()) {
            return;
        }
        String sqlInsert = "INSERT IGNORE INTO usuarios (nombre, contrasenia, es_admin) VALUES (?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sqlInsert)) {
            for (String registro : seed.split(";")) {
                String[] datos = registro.split(",");
                if (datos.length == 3) {
                    String hashSeguro = BCrypt.hashpw(datos[1].trim(), BCrypt.gensalt(12));
                    ps.setString(1, datos[0].trim());
                    ps.setString(2, hashSeguro);
                    ps.setBoolean(3, Boolean.parseBoolean(datos[2].trim()));
                    ps.addBatch();
                }
            }
            ps.executeBatch();
            System.out.println("Usuarios iniciales cargados desde configuración externa.");
        }
    }

    public static Connection obtenerConexion() throws SQLException {
        String urlCompleta = props.getProperty("db.host") +
                             props.getProperty("db.nombre") +
                             props.getProperty("db.parametros");
        return DriverManager.getConnection(
                urlCompleta,
                props.getProperty("db.usuario"),
                props.getProperty("db.password")
        );
    }
}