/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Interface.java to edit this template
 */
package listener;

import java.util.List;

/**
 *
 * @author axelm
 */
public interface ListenerServidor {
    default void onLoginExitoso(String mensaje, boolean esAdmin) {}
    default void onLoginFallido(String motivo) {}
    default void onErrorConexion(String error) {}
    default void onCandidatosRecibidos(List<String[]> candidatos) {}
    default void onVotoConfirmado(String mensaje) {}
    default void onVotoRechazado(String motivo) {}
    default void onEleccionesRecibidas(List<String[]> elecciones){}
    // Administrador
    /** Cada elemento: {id, titulo, estado, fechaCreacion, fechaCierre} */
    default void onEleccionesAdminRecibidas(List<String[]> elecciones) {}
    /** Cada elemento: {nombre, apellidoPaterno, apellidoMaterno} */
    default void onCandidatosAdminRecibidos(List<String[]> candidatos) {}
    default void onOperacionAdminExitosa(String mensaje) {}
    default void onOperacionAdminFallida(String motivo) {}
}
