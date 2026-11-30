package org.itson;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;
import listener.ListenerServidor;

public class UsuarioTCP {
    private final String host;
    private final int puerto;
    private Socket socket;
    private PrintWriter salidaServidor;
    private BufferedReader entradaServidor;

    public UsuarioTCP(String host, int puerto) {
        this.host = host;
        this.puerto = puerto;
    }

    public void conectar(ListenerServidor listener) throws IOException {
        System.setProperty("javax.net.ssl.trustStore", "cliente.truststore");
        System.setProperty("javax.net.ssl.trustStorePassword", "ClaveTruststore123");
        SSLSocketFactory sslFactory = (SSLSocketFactory) SSLSocketFactory.getDefault();
        SSLSocket sslSocket = (SSLSocket) sslFactory.createSocket(this.host, this.puerto);
        sslSocket.setEnabledProtocols(new String[]{"TLSv1.3", "TLSv1.2"});
        sslSocket.startHandshake();
        this.socket = sslSocket;
        this.salidaServidor = new PrintWriter(sslSocket.getOutputStream(), true);
        this.entradaServidor = new BufferedReader(new InputStreamReader(sslSocket.getInputStream()));
        new Thread(new EscuchaServidor(this.entradaServidor, listener)).start();
    }

    public void enviarCredenciales(String usuario, String contrasenia) {
        if (salidaServidor != null) {
            salidaServidor.println("LOGIN|" + usuario + "|" + contrasenia);
        }
    }

    public void desconectar() {
        try {
            if (salidaServidor != null) {
                salidaServidor.println("SALIR");
            }
            if (socket != null && !socket.isClosed()) {
                socket.close();
            }
        } catch (IOException ignored) {}
    }
}