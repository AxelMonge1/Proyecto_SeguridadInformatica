package org.itson;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;
import java.util.Properties;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;
import listener.ListenerServidor;

public class UsuarioTCP {
    private static final Properties props = new Properties();
    private final String host;
    private final int puerto;
    private Socket socket;
    private PrintWriter salidaServidor;
    private BufferedReader entradaServidor;
    private EscuchaServidor escuchaServidor;

    static {
        try (InputStream input = UsuarioTCP.class.getClassLoader().getResourceAsStream("client.properties")) {
            if (input == null) {
                throw new RuntimeException("No se encontró el archivo client.properties.");
            }
            props.load(input);
        } catch (IOException e) {
            throw new RuntimeException("Error al leer client.properties: " + e.getMessage(), e);
        }
    }

    public UsuarioTCP() {
        this.host = props.getProperty("server.host", "127.0.0.1");
        this.puerto = Integer.parseInt(props.getProperty("server.port", "5000"));
    }

    public UsuarioTCP(String host, int puerto) {
        this.host = host;
        this.puerto = puerto;
    }

    public void conectar(ListenerServidor listener) throws IOException {
        System.setProperty("javax.net.ssl.trustStore", props.getProperty("ssl.truststore"));
        System.setProperty("javax.net.ssl.trustStorePassword", props.getProperty("ssl.truststore.password"));
        SSLSocketFactory sslFactory = (SSLSocketFactory) SSLSocketFactory.getDefault();
        SSLSocket sslSocket = (SSLSocket) sslFactory.createSocket(this.host, this.puerto);
        sslSocket.setEnabledProtocols(new String[]{"TLSv1.3", "TLSv1.2"});
        sslSocket.startHandshake();
        this.socket = sslSocket;
        this.salidaServidor = new PrintWriter(sslSocket.getOutputStream(), true);
        this.entradaServidor = new BufferedReader(new InputStreamReader(sslSocket.getInputStream()));
        this.escuchaServidor = new EscuchaServidor(this.entradaServidor, listener);
        Thread hiloEscucha = new Thread(this.escuchaServidor);
        hiloEscucha.setDaemon(true);
        hiloEscucha.start();
    }

    public void setListener(ListenerServidor listener) {
        if (this.escuchaServidor != null) {
            this.escuchaServidor.setListener(listener);
        }
    }

    public void enviarMensaje(String mensaje) {
        if (salidaServidor != null) {
            salidaServidor.println(mensaje);
        }
    }

    public void enviarCredenciales(String usuario, String contrasenia) {
        enviarMensaje("LOGIN|" + usuario + "|" + contrasenia);
    }

    public void solicitarEleccionesUsuario() {
        enviarMensaje("OBTENER_ELECCIONES_USUARIO");
    }

    public void solicitarCandidatos(String idEleccion) {
        enviarMensaje("OBTENER_CANDIDATOS|" + idEleccion);
    }

    public void emitirVoto(String idEleccion, String idCandidato) {
        enviarMensaje("EMITIR_VOTO|" + idEleccion + "|" + idCandidato);
    }

    // --- Administrador ---

    public void solicitarEleccionesAdmin() {
        enviarMensaje("LISTAR_ELECCIONES_ADMIN");
    }

    public void crearEleccion(String titulo) {
        enviarMensaje("CREAR_ELECCION|" + titulo);
    }

    public void finalizarEleccion(String idEleccion) {
        enviarMensaje("FINALIZAR_ELECCION|" + idEleccion);
    }

    public void solicitarCandidatosAdmin(String idEleccion) {
        enviarMensaje("OBTENER_CANDIDATOS_ADMIN|" + idEleccion);
    }

    public void agregarCandidato(String nombres, String apellidoPaterno, String apellidoMaterno,
                                 String partido, String idEleccion) {
        enviarMensaje("AGREGAR_CANDIDATO|" + nombres + "|" + apellidoPaterno + "|" + apellidoMaterno
                + "|" + partido + "|" + idEleccion);
    }

    /** Los datos viajan separados por | ; # así que no se permiten en los campos de texto. */
    public static boolean textoValido(String texto) {
        return texto != null && !texto.contains("|") && !texto.contains(";") && !texto.contains("#");
    }

    public void desconectar() {
        try {
            if (this.escuchaServidor != null) {
                this.escuchaServidor.marcarCierreVoluntario();
            }
            if (salidaServidor != null) {
                salidaServidor.println("SALIR");
            }
            if (socket != null && !socket.isClosed()) {
                socket.close();
            }
        } catch (IOException ignored) {
        } finally {
            this.escuchaServidor = null;
        }
    }
}