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
    private boolean esAdmin = false;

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
                } else if (esComandoAdmin(mensaje)) {
                    salida.println(procesarComandoAdmin(mensaje));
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
                        this.esAdmin = rol.equals("ADMIN");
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

    private boolean esComandoAdmin(String mensaje) {
        return mensaje.equals("LISTAR_ELECCIONES_ADMIN")
                || mensaje.startsWith("CREAR_ELECCION|")
                || mensaje.startsWith("FINALIZAR_ELECCION|")
                || mensaje.startsWith("OBTENER_CANDIDATOS_ADMIN|")
                || mensaje.startsWith("AGREGAR_CANDIDATO|");
    }

    private String procesarComandoAdmin(String mensaje) {
        if (!esAdmin) {
            return "ADMIN_ERROR:Operación no autorizada.";
        }
        String correo = sesion.getNombreUsuario();
        if (mensaje.equals("LISTAR_ELECCIONES_ADMIN")) {
            return ServidorTCP.listarEleccionesAdmin();
        }
        if (mensaje.startsWith("CREAR_ELECCION|")) {
            String titulo = mensaje.substring("CREAR_ELECCION|".length());
            return ServidorTCP.registrarEleccion(correo, titulo);
        }
        if (mensaje.startsWith("FINALIZAR_ELECCION|")) {
            String id = mensaje.substring("FINALIZAR_ELECCION|".length());
            return ServidorTCP.finalizarEleccion(correo, id);
        }
        if (mensaje.startsWith("OBTENER_CANDIDATOS_ADMIN|")) {
            String id = mensaje.substring("OBTENER_CANDIDATOS_ADMIN|".length());
            return ServidorTCP.obtenerCandidatosAdmin(id);
        }
        // AGREGAR_CANDIDATO|nombres|apellidoPaterno|apellidoMaterno|partido|idEleccion
        String[] partes = mensaje.split("\\|", -1);
        if (partes.length != 6) {
            return "ADMIN_ERROR:Datos del candidato incompletos o con caracteres no permitidos.";
        }
        return ServidorTCP.registrarCandidato(correo, partes[1], partes[2], partes[3], partes[4], partes[5]);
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