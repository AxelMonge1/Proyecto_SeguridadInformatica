package org.itson;

import java.io.BufferedReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import javax.swing.SwingUtilities;
import listener.ListenerServidor;

public class EscuchaServidor implements Runnable {
    private final BufferedReader entrada;
    private volatile ListenerServidor listener;
    private volatile boolean cierreVoluntario = false;

    public EscuchaServidor(BufferedReader entrada, ListenerServidor listener) {
        this.entrada = entrada;
        this.listener = listener;
    }

    public void setListener(ListenerServidor listener) {
        this.listener = listener;
    }

    public void marcarCierreVoluntario() {
        this.cierreVoluntario = true;
        this.listener = null;
    }

    @Override
    public void run() {
        try {
            String respuesta;
            while (!cierreVoluntario && (respuesta = entrada.readLine()) != null) {
                ListenerServidor actual = this.listener;
                if (actual == null) continue;

                if (respuesta.startsWith("LOGIN_OK|")) {
                    String[] partes = respuesta.split("\\|", 3);
                    if (partes.length == 3) {
                        boolean esAdmin = partes[1].equals("ADMIN");
                        String textoBienvenida = partes[2];
                        SwingUtilities.invokeLater(() -> actual.onLoginExitoso(textoBienvenida, esAdmin));
                    }
                } else if (respuesta.startsWith("LOGIN_ERROR:")) {
                    String motivo = respuesta.substring("LOGIN_ERROR:".length());
                    SwingUtilities.invokeLater(() -> actual.onLoginFallido(motivo));
                } else if (respuesta.startsWith("ELECCIONES_USUARIO|")) {
                    String payload = respuesta.substring("ELECCIONES_USUARIO|".length());
                    List<String[]> elecciones = parsearLista(payload, 4);
                    SwingUtilities.invokeLater(() -> actual.onEleccionesRecibidas(elecciones));
                } else if (respuesta.startsWith("CANDIDATOS|")) {
                    String payload = respuesta.substring("CANDIDATOS|".length());
                    List<String[]> candidatos = parsearLista(payload, 3);
                    SwingUtilities.invokeLater(() -> actual.onCandidatosRecibidos(candidatos));
                } else if (respuesta.startsWith("VOTO_OK|")) {
                    String mensaje = respuesta.substring("VOTO_OK|".length());
                    SwingUtilities.invokeLater(() -> actual.onVotoConfirmado(mensaje));
                } else if (respuesta.startsWith("VOTO_ERROR:")) {
                    String motivo = respuesta.substring("VOTO_ERROR:".length());
                    SwingUtilities.invokeLater(() -> actual.onVotoRechazado(motivo));
                } else if (respuesta.startsWith("ELECCIONES_ADMIN|")) {
                    String payload = respuesta.substring("ELECCIONES_ADMIN|".length());
                    List<String[]> elecciones = parsearLista(payload, 5);
                    SwingUtilities.invokeLater(() -> actual.onEleccionesAdminRecibidas(elecciones));
                } else if (respuesta.startsWith("CANDIDATOS_ADMIN|")) {
                    String payload = respuesta.substring("CANDIDATOS_ADMIN|".length());
                    List<String[]> candidatos = parsearLista(payload, 3);
                    SwingUtilities.invokeLater(() -> actual.onCandidatosAdminRecibidos(candidatos));
                } else if (respuesta.startsWith("ADMIN_OK|")) {
                    String mensaje = respuesta.substring("ADMIN_OK|".length());
                    SwingUtilities.invokeLater(() -> actual.onOperacionAdminExitosa(mensaje));
                } else if (respuesta.startsWith("ADMIN_ERROR:")) {
                    String motivo = respuesta.substring("ADMIN_ERROR:".length());
                    SwingUtilities.invokeLater(() -> actual.onOperacionAdminFallida(motivo));
                }
            }

            ListenerServidor actual = this.listener;
            if (!cierreVoluntario && actual != null) {
                SwingUtilities.invokeLater(() -> actual.onErrorConexion("El servidor cerró la conexión."));
            }
        } catch (IOException e) {
            ListenerServidor actual = this.listener;
            if (!cierreVoluntario && actual != null) {
                SwingUtilities.invokeLater(() -> actual.onErrorConexion("Se perdió la conexión con el servidor."));
            }
        }
    }

    private List<String[]> parsearLista(String payload, int columnasEsperadas) {
        List<String[]> lista = new ArrayList<>();
        if (payload == null || payload.isEmpty() || "VACIO".equalsIgnoreCase(payload)) {
            return lista;
        }
        String[] registros = payload.split("#");
        for (String reg : registros) {
            String[] campos = reg.split(";", columnasEsperadas);
            if (campos.length == columnasEsperadas) {
                lista.add(campos);
            }
        }
        return lista;
    }
}