package org.itson;

import java.io.*;
import java.net.*;
import java.util.concurrent.atomic.AtomicInteger;

public class ManejadorCliente implements Runnable {
    private final Socket socket;
    private final SesionUsuario sesion;
    private final AtomicInteger conexionesActivas;
    private final int maxConexiones;
    private int idUsuario = -1;

    public ManejadorCliente(Socket socket, AtomicInteger conexionesActivas, int maxConexiones) {
        this.socket = socket;
        this.sesion = new SesionUsuario();
        this.conexionesActivas = conexionesActivas;
        this.maxConexiones = maxConexiones;
    }

    @Override
    public void run() {
        String ipCliente = socket.getInetAddress().getHostAddress();
        System.out.println("Nueva conexión desde " + ipCliente +
                " | Activos: " + conexionesActivas.get() + "/" + maxConexiones);
        try (
                BufferedReader entrada = new BufferedReader(new InputStreamReader(socket.getInputStream()));
                PrintWriter salida = new PrintWriter(socket.getOutputStream(), true)
        ) {
            if (!ejecutarInicioSesion(entrada, salida)) {
                return;
            }
            String mensaje;
            while ((mensaje = entrada.readLine()) != null) {
                if (mensaje.equalsIgnoreCase("SALIR") || mensaje.equalsIgnoreCase("/SALIR")) {
                    salida.println("Desconectando");
                    break;
                }
                if (mensaje.equals("OBTENER_ELECCIONES_USUARIO")) {
                    String respuesta = ServidorTCP.obtenerEleccionesUsuario(this.idUsuario);
                    salida.println(respuesta);
                } else if (mensaje.startsWith("OBTENER_CANDIDATOS|")) {
                    String[] partes = mensaje.split("\\|", 2);
                    if (partes.length == 2) {
                        String respuesta = ServidorTCP.obtenerCandidatos(partes[1]);
                        salida.println(respuesta);
                    }
                } else if (mensaje.startsWith("EMITIR_VOTO|")) {
                    String[] partes = mensaje.split("\\|", 3);
                    if (partes.length == 3) {
                        String respuesta = ServidorTCP.emitirVoto(this.idUsuario, sesion.getNombreUsuario(), partes[1], partes[2]);
                        salida.println(respuesta);
                    }
                } else {
                    System.out.println("[" + sesion.getNombreUsuario() + "]: " + mensaje);
                }
            }
        } catch (IOException e) {
            System.out.println("Conexión perdida abruptamente con " + sesion.getNombreUsuario() + " (" + ipCliente + ")");
        } finally {
            cerrarConexion();
        }
    }

    private boolean ejecutarInicioSesion(BufferedReader entrada, PrintWriter salida) throws IOException {
        String linea;
        while ((linea = entrada.readLine()) != null) {
            if (linea.equalsIgnoreCase("SALIR") || linea.equalsIgnoreCase("/SALIR")) {
                return false;
            }
            if (linea.startsWith("LOGIN|")) {
                String[] partes = linea.split("\\|");
                if (partes.length == 3) {
                    String correo = partes[1];
                    String pass = partes[2];
                    String resultado = ServidorTCP.validarLogin(correo, pass);
                    if (resultado.startsWith("OK_ADMIN|") || resultado.startsWith("OK_USER|")) {
                        String[] datos = resultado.split("\\|", 3);
                        String rol = datos[0].equals("OK_ADMIN") ? "ADMIN" : "USER";
                        this.idUsuario = Integer.parseInt(datos[1]);
                        String nombreUsuario = datos[2];
                        sesion.setNombreUsuario(correo);
                        sesion.setAutenticado(true);
                        salida.println("LOGIN_OK|" + rol + "|Bienvenido, " + nombreUsuario);
                        return true;
                    } else {
                        salida.println("LOGIN_ERROR:" + resultado);
                        if (resultado.contains("sesión activa")) {
                            return false;
                        }
                    }
                }
            }
        }
        return false;
    }

    private void cerrarConexion() {
        try {
            socket.close();
        } catch (IOException e) {}
        if (sesion.isAutenticado()) {
            ServidorTCP.liberarUsuario(sesion.getNombreUsuario());
        }
        int restantes = conexionesActivas.decrementAndGet();
        System.out.println("Cliente desconectado (" + sesion.getNombreUsuario() + ") | Activos: " + restantes);
    }
}