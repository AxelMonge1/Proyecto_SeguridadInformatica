package org.itson.DBConection;

import java.io.IOException;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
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
            String sqlUsuarios = "CREATE TABLE IF NOT EXISTS usuarios (" +
                    "id INT AUTO_INCREMENT PRIMARY KEY, " +
                    "correo VARCHAR(100) NOT NULL UNIQUE, " +
                    "nombre VARCHAR(100) NOT NULL, " +
                    "contrasenia VARCHAR(60) NOT NULL, " +
                    "es_admin BOOLEAN NOT NULL DEFAULT FALSE)";
            stmt.executeUpdate(sqlUsuarios);
            String sqlElecciones = "CREATE TABLE IF NOT EXISTS elecciones (" +
                    "id INT AUTO_INCREMENT PRIMARY KEY, " +
                    "titulo VARCHAR(150) NOT NULL, " +
                    "descripcion TEXT, " +
                    "estado VARCHAR(20) NOT NULL DEFAULT 'CREADA', " +
                    "fecha_creacion TIMESTAMP DEFAULT CURRENT_TIMESTAMP, " +
                    "fecha_cierre TIMESTAMP NULL)";
            stmt.executeUpdate(sqlElecciones);
            // Migración: el estado pasa de ENUM a texto para admitir 'FINALIZADA'
            stmt.executeUpdate("ALTER TABLE elecciones MODIFY estado VARCHAR(20) NOT NULL DEFAULT 'CREADA'");
            String sqlCandidatos = "CREATE TABLE IF NOT EXISTS candidatos (" +
                    "id INT AUTO_INCREMENT PRIMARY KEY, " +
                    "eleccion_id INT NOT NULL, " +
                    "nombre VARCHAR(100) NOT NULL, " +
                    "apellido_paterno VARCHAR(100), " +
                    "apellido_materno VARCHAR(100), " +
                    "partido VARCHAR(100), " +
                    "propuesta VARCHAR(255), " +
                    "FOREIGN KEY (eleccion_id) REFERENCES elecciones(id) ON DELETE CASCADE)";
            stmt.executeUpdate(sqlCandidatos);
            // Migración para bases de datos creadas con el esquema anterior
            agregarColumnaSiNoExiste(conn, nombreBD, "candidatos", "apellido_paterno", "VARCHAR(100)");
            agregarColumnaSiNoExiste(conn, nombreBD, "candidatos", "apellido_materno", "VARCHAR(100)");
            agregarColumnaSiNoExiste(conn, nombreBD, "candidatos", "partido", "VARCHAR(100)");
            String sqlPadron = "CREATE TABLE IF NOT EXISTS padron (" +
                    "id INT AUTO_INCREMENT PRIMARY KEY, " +
                    "eleccion_id INT NOT NULL, " +
                    "usuario_id INT NOT NULL, " +
                    "ya_voto BOOLEAN NOT NULL DEFAULT FALSE, " +
                    "UNIQUE KEY uk_eleccion_usuario (eleccion_id, usuario_id), " +
                    "FOREIGN KEY (eleccion_id) REFERENCES elecciones(id) ON DELETE CASCADE, " +
                    "FOREIGN KEY (usuario_id) REFERENCES usuarios(id) ON DELETE CASCADE)";
            stmt.executeUpdate(sqlPadron);
            String sqlVotos = "CREATE TABLE IF NOT EXISTS votos (" +
                    "id INT AUTO_INCREMENT PRIMARY KEY, " +
                    "eleccion_id INT NOT NULL, " +
                    "candidato_id INT NOT NULL, " +
                    "fecha_hora TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3), " +
                    "hash_anterior VARCHAR(64) NOT NULL, " +
                    "hash_actual VARCHAR(64) NOT NULL UNIQUE, " +
                    "FOREIGN KEY (eleccion_id) REFERENCES elecciones(id), " +
                    "FOREIGN KEY (candidato_id) REFERENCES candidatos(id))";
            stmt.executeUpdate(sqlVotos);
            String sqlAuditoria = "CREATE TABLE IF NOT EXISTS auditoria (" +
                    "id INT AUTO_INCREMENT PRIMARY KEY, " +
                    "fecha_hora TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3), " +
                    "tipo_evento VARCHAR(50) NOT NULL, " +
                    "usuario_correo VARCHAR(100) NULL, " +
                    "detalle VARCHAR(255) NOT NULL)";
            stmt.executeUpdate(sqlAuditoria);
            cargarUsuariosIniciales(conn);
            System.out.println("Esquema completo de base de datos inicializado correctamente.");
        } catch (SQLException e) {
            System.err.println("Error al inicializar MySQL: " + e.getMessage());
        }
    }

    private static void agregarColumnaSiNoExiste(Connection conn, String bd, String tabla,
                                                 String columna, String definicion) throws SQLException {
        String sqlExiste = "SELECT 1 FROM INFORMATION_SCHEMA.COLUMNS " +
                "WHERE TABLE_SCHEMA = ? AND TABLE_NAME = ? AND COLUMN_NAME = ?";
        try (PreparedStatement ps = conn.prepareStatement(sqlExiste)) {
            ps.setString(1, bd);
            ps.setString(2, tabla);
            ps.setString(3, columna);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return;
                }
            }
        }
        try (Statement stmt = conn.createStatement()) {
            stmt.executeUpdate("ALTER TABLE " + tabla + " ADD COLUMN " + columna + " " + definicion);
        }
    }

    private static void cargarUsuariosIniciales(Connection conn) throws SQLException {
        String seed = props.getProperty("seed.usuarios");
        if (seed == null || seed.isBlank()) {
            return;
        }
        String sqlInsert = "INSERT IGNORE INTO usuarios (correo, nombre, contrasenia, es_admin) VALUES (?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sqlInsert)) {
            for (String registro : seed.split(";")) {
                String[] datos = registro.split(",");
                if (datos.length == 4) {
                    String hashSeguro = BCrypt.hashpw(datos[2].trim(), BCrypt.gensalt(12));
                    ps.setString(1, datos[0].trim().toLowerCase());
                    ps.setString(2, datos[1].trim());
                    ps.setString(3, hashSeguro);
                    ps.setBoolean(4, Boolean.parseBoolean(datos[3].trim()));
                    ps.addBatch();
                }
            }
            ps.executeBatch();
            System.out.println("Usuarios iniciales verificados desde configuración externa.");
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