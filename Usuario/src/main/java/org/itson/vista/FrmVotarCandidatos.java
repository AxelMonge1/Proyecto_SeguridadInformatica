/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/GUIForms/JFrame.java to edit this template
 */
package org.itson.vista;

import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import listener.ListenerServidor;
import org.itson.UsuarioTCP;
import org.itson.vista.FrmLogin;
import org.itson.vista.FrmUsuario;

/**
 *
 * @author axelm
 */
public class FrmVotarCandidatos extends javax.swing.JFrame implements ListenerServidor{
    private FrmUsuario frmUsuario;
    private UsuarioTCP usuarioTCP;
    private String idEleccion;
    private String tituloEleccion;
    private final List<String[]> listaCandidatos = new ArrayList<>();
    private JLabel[] lblNombres;
    private JTextField[] txtNombres;
    private JLabel[] lblPartidos;
    private JTextField[] txtPartidos;
    private JButton[] botonesVotar;
    /**
     * Creates new form FrmVotarCandidatos
     */
    public FrmVotarCandidatos() {
        initComponents();
        setLocationRelativeTo(null);
        inicializarSlotsYEventos();
        configurarCierreSeguro();
    }
    
    public FrmVotarCandidatos(FrmUsuario frmUsuario, UsuarioTCP usuarioTCP, String idEleccion, String titulo, String descripcion) {
        this();
        this.frmUsuario = frmUsuario;
        this.usuarioTCP = usuarioTCP;
        this.idEleccion = idEleccion;
        this.tituloEleccion = titulo;
        setTitle("Votación: " + titulo);
        actualizarVisibilidadSlots(0);
        if (this.usuarioTCP != null) {
            this.usuarioTCP.setListener(this);
            this.usuarioTCP.solicitarCandidatos(this.idEleccion);
        }
    }
    
    private void inicializarSlotsYEventos() {
        lblNombres = new JLabel[]{lblNombre1, lblNombre2, lblNombre3, lblNombre4};
        txtNombres = new JTextField[]{txtNombre1, txtNombre2, txtNombre3, txtNombre4};
        lblPartidos = new JLabel[]{lblPartido1, lblPartido2, lblPartido3, lblPartido4};
        txtPartidos = new JTextField[]{txtPartido1, txtPartido2, txtPartido3, txtPartido4};
        botonesVotar = new JButton[]{btnVotar1, btnVotar2, btnVotar3, btnVotar4};
        for (int i = 0; i < 4; i++) {
            txtNombres[i].setEditable(false);
            txtPartidos[i].setEditable(false);
            botonesVotar[i].setEnabled(false);
        }
        btnVotar2.addActionListener(evt -> votarPorIndice(1));
        btnVotar3.addActionListener(evt -> votarPorIndice(2));
        btnVotar4.addActionListener(evt -> votarPorIndice(3));
        btnVolver.addActionListener(evt -> volverAElecciones());
    }
    
    private void actualizarVisibilidadSlots(int cantidadVisible) {
        for (int i = 0; i < 4; i++) {
            boolean visible = i < cantidadVisible;
            lblNombres[i].setVisible(visible);
            txtNombres[i].setVisible(visible);
            lblPartidos[i].setVisible(visible);
            txtPartidos[i].setVisible(visible);
            botonesVotar[i].setVisible(visible);
            botonesVotar[i].setEnabled(visible);
        }
    }
    
    private void habilitarBotonesVoto(boolean habilitar) {
        for (int i = 0; i < listaCandidatos.size() && i < 4; i++) {
            botonesVotar[i].setEnabled(habilitar);
        }
    }
    
    private void votarPorIndice(int indice) {
        if (indice < 0 || indice >= listaCandidatos.size()) {
            return;
        }
        String[] candidato = listaCandidatos.get(indice);
        String idCandidato = candidato[0];
        String nombre = candidato[1];
        String partido = candidato[2];
        int confirmar = JOptionPane.showConfirmDialog(
                this,
                "¿Confirmas tu voto por:\n\n"
                + "Candidato: " + nombre + "\n"
                + "Partido: " + partido + "\n"
                + "Elección: " + tituloEleccion + "\n\n"
                + "Solo puedes votar una vez y esta acción no se puede deshacer.",
                "Confirmar voto",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.QUESTION_MESSAGE
        );
        if (confirmar == JOptionPane.YES_OPTION && this.usuarioTCP != null) {
            habilitarBotonesVoto(false);
            this.usuarioTCP.emitirVoto(this.idEleccion, idCandidato);
        }
    }
    
    private void volverAElecciones() {
        if (this.frmUsuario != null) {
            this.frmUsuario.recargarElecciones();
            this.frmUsuario.setVisible(true);
        }
        this.dispose();
    }
    
    private void configurarCierreSeguro() {
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                if (usuarioTCP != null) {
                    usuarioTCP.desconectar();
                }
            }
        });
    }

    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */
    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        btnVotar1 = new javax.swing.JButton();
        btnVotar2 = new javax.swing.JButton();
        btnVotar3 = new javax.swing.JButton();
        btnVotar4 = new javax.swing.JButton();
        lblNombre1 = new javax.swing.JLabel();
        txtNombre2 = new javax.swing.JTextField();
        lblNombre2 = new javax.swing.JLabel();
        txtNombre1 = new javax.swing.JTextField();
        lblNombre3 = new javax.swing.JLabel();
        txtNombre4 = new javax.swing.JTextField();
        lblNombre4 = new javax.swing.JLabel();
        txtNombre3 = new javax.swing.JTextField();
        lblPartido1 = new javax.swing.JLabel();
        txtPartido3 = new javax.swing.JTextField();
        lblPartido2 = new javax.swing.JLabel();
        txtPartido1 = new javax.swing.JTextField();
        txtPartido2 = new javax.swing.JTextField();
        lblPartido3 = new javax.swing.JLabel();
        lblPartido4 = new javax.swing.JLabel();
        txtPartido4 = new javax.swing.JTextField();
        btnVolver = new javax.swing.JButton();

        setDefaultCloseOperation(javax.swing.WindowConstants.EXIT_ON_CLOSE);

        btnVotar1.setText("Votar");
        btnVotar1.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnVotar1ActionPerformed(evt);
            }
        });

        btnVotar2.setText("Votar");
        btnVotar2.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnVotar2ActionPerformed(evt);
            }
        });

        btnVotar3.setText("Votar");
        btnVotar3.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnVotar3ActionPerformed(evt);
            }
        });

        btnVotar4.setText("Votar");
        btnVotar4.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnVotar4ActionPerformed(evt);
            }
        });

        lblNombre1.setText("Nombre:");

        lblNombre2.setText("Nombre:");

        lblNombre3.setText("Nombre:");

        lblNombre4.setText("Nombre:");

        lblPartido1.setText("Partido:");

        lblPartido2.setText("Partido:");

        lblPartido3.setText("Partido:");

        lblPartido4.setText("Partido:");

        btnVolver.setText("Volver");
        btnVolver.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnVolverActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(getContentPane());
        getContentPane().setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(layout.createSequentialGroup()
                        .addGap(45, 45, 45)
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                            .addComponent(lblPartido1)
                            .addComponent(lblNombre1))
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addGroup(layout.createSequentialGroup()
                                .addGap(111, 111, 111)
                                .addComponent(lblNombre2))
                            .addGroup(layout.createSequentialGroup()
                                .addGap(113, 113, 113)
                                .addComponent(lblPartido2)))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                    .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, layout.createSequentialGroup()
                        .addGap(36, 36, 36)
                        .addComponent(btnVotar1)
                        .addGap(84, 84, 84)
                        .addComponent(btnVotar2)
                        .addGap(80, 80, 80)))
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                    .addGroup(layout.createSequentialGroup()
                        .addComponent(btnVotar3)
                        .addGap(86, 86, 86)
                        .addComponent(btnVotar4)
                        .addGap(31, 31, 31))
                    .addGroup(layout.createSequentialGroup()
                        .addGap(17, 17, 17)
                        .addComponent(lblPartido3)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addComponent(lblPartido4)
                        .addGap(47, 47, 47))))
            .addGroup(layout.createSequentialGroup()
                .addGap(177, 177, 177)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                    .addComponent(txtNombre2, javax.swing.GroupLayout.DEFAULT_SIZE, 101, Short.MAX_VALUE)
                    .addComponent(txtPartido2))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, layout.createSequentialGroup()
                        .addGap(0, 0, Short.MAX_VALUE)
                        .addComponent(lblNombre3)
                        .addGap(115, 115, 115)
                        .addComponent(lblNombre4)
                        .addGap(44, 44, 44))
                    .addGroup(layout.createSequentialGroup()
                        .addGap(17, 17, 17)
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addGroup(layout.createSequentialGroup()
                                .addComponent(txtNombre3, javax.swing.GroupLayout.PREFERRED_SIZE, 101, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                                .addComponent(txtNombre4, javax.swing.GroupLayout.PREFERRED_SIZE, 101, javax.swing.GroupLayout.PREFERRED_SIZE))
                            .addGroup(layout.createSequentialGroup()
                                .addComponent(txtPartido3, javax.swing.GroupLayout.PREFERRED_SIZE, 101, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                                .addComponent(txtPartido4, javax.swing.GroupLayout.PREFERRED_SIZE, 101, javax.swing.GroupLayout.PREFERRED_SIZE)))
                        .addGap(17, 17, 17))))
            .addGroup(layout.createSequentialGroup()
                .addContainerGap()
                .addComponent(btnVolver)
                .addGap(0, 0, Short.MAX_VALUE))
            .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                .addGroup(layout.createSequentialGroup()
                    .addGap(24, 24, 24)
                    .addComponent(txtNombre1, javax.swing.GroupLayout.PREFERRED_SIZE, 101, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addContainerGap(480, Short.MAX_VALUE)))
            .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                .addGroup(layout.createSequentialGroup()
                    .addGap(27, 27, 27)
                    .addComponent(txtPartido1, javax.swing.GroupLayout.PREFERRED_SIZE, 98, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addContainerGap(480, Short.MAX_VALUE)))
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, layout.createSequentialGroup()
                .addGap(38, 38, 38)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(lblNombre1)
                    .addComponent(lblNombre2)
                    .addComponent(lblNombre3)
                    .addComponent(lblNombre4))
                .addGap(30, 30, 30)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(txtNombre2, javax.swing.GroupLayout.PREFERRED_SIZE, 69, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(txtNombre4, javax.swing.GroupLayout.PREFERRED_SIZE, 69, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(txtNombre3, javax.swing.GroupLayout.PREFERRED_SIZE, 69, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, 52, Short.MAX_VALUE)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(lblPartido1)
                    .addComponent(lblPartido2)
                    .addComponent(lblPartido3)
                    .addComponent(lblPartido4))
                .addGap(33, 33, 33)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(txtPartido3, javax.swing.GroupLayout.PREFERRED_SIZE, 54, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(txtPartido2, javax.swing.GroupLayout.PREFERRED_SIZE, 54, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(txtPartido4, javax.swing.GroupLayout.PREFERRED_SIZE, 54, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(51, 51, 51)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(btnVotar1)
                    .addComponent(btnVotar2)
                    .addComponent(btnVotar3)
                    .addComponent(btnVotar4))
                .addGap(39, 39, 39)
                .addComponent(btnVolver)
                .addContainerGap())
            .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                .addGroup(layout.createSequentialGroup()
                    .addGap(82, 82, 82)
                    .addComponent(txtNombre1, javax.swing.GroupLayout.PREFERRED_SIZE, 69, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addContainerGap(299, Short.MAX_VALUE)))
            .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, layout.createSequentialGroup()
                    .addContainerGap(249, Short.MAX_VALUE)
                    .addComponent(txtPartido1, javax.swing.GroupLayout.PREFERRED_SIZE, 54, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addGap(147, 147, 147)))
        );

        pack();
    }// </editor-fold>//GEN-END:initComponents

    private void btnVotar1ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnVotar1ActionPerformed
        // TODO add your handling code here:
        votarPorIndice(0);
    }//GEN-LAST:event_btnVotar1ActionPerformed

    private void btnVotar2ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnVotar2ActionPerformed
        // TODO add your handling code here:
        votarPorIndice(1);
    }//GEN-LAST:event_btnVotar2ActionPerformed

    private void btnVotar3ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnVotar3ActionPerformed
        // TODO add your handling code here:}
        votarPorIndice(2);
    }//GEN-LAST:event_btnVotar3ActionPerformed

    private void btnVotar4ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnVotar4ActionPerformed
        // TODO add your handling code here:
        votarPorIndice(3);
    }//GEN-LAST:event_btnVotar4ActionPerformed

    private void btnVolverActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnVolverActionPerformed
        // TODO add your handling code here:
        volverAElecciones();
    }//GEN-LAST:event_btnVolverActionPerformed

    /**
     * @param args the command line arguments
     */
    public static void main(String args[]) {
        /* Set the Nimbus look and feel */
        //<editor-fold defaultstate="collapsed" desc=" Look and feel setting code (optional) ">
        /* If Nimbus (introduced in Java SE 6) is not available, stay with the default look and feel.
         * For details see http://download.oracle.com/javase/tutorial/uiswing/lookandfeel/plaf.html 
         */
        try {
            for (javax.swing.UIManager.LookAndFeelInfo info : javax.swing.UIManager.getInstalledLookAndFeels()) {
                if ("Nimbus".equals(info.getName())) {
                    javax.swing.UIManager.setLookAndFeel(info.getClassName());
                    break;
                }
            }
        } catch (ClassNotFoundException ex) {
            java.util.logging.Logger.getLogger(FrmVotarCandidatos.class.getName()).log(java.util.logging.Level.SEVERE, null, ex);
        } catch (InstantiationException ex) {
            java.util.logging.Logger.getLogger(FrmVotarCandidatos.class.getName()).log(java.util.logging.Level.SEVERE, null, ex);
        } catch (IllegalAccessException ex) {
            java.util.logging.Logger.getLogger(FrmVotarCandidatos.class.getName()).log(java.util.logging.Level.SEVERE, null, ex);
        } catch (javax.swing.UnsupportedLookAndFeelException ex) {
            java.util.logging.Logger.getLogger(FrmVotarCandidatos.class.getName()).log(java.util.logging.Level.SEVERE, null, ex);
        }
        //</editor-fold>

        /* Create and display the form */
        java.awt.EventQueue.invokeLater(new Runnable() {
            public void run() {
                new FrmVotarCandidatos().setVisible(true);
            }
        });
    }
    
    @Override
    public void onCandidatosRecibidos(List<String[]> candidatos) {
        SwingUtilities.invokeLater(() -> {
            listaCandidatos.clear();
            if (candidatos == null || candidatos.isEmpty()) {
                actualizarVisibilidadSlots(0);
                JOptionPane.showMessageDialog(this, "Esta elección aún no tiene candidatos registrados.");
                return;
            }
            int limite = Math.min(candidatos.size(), 4);
            for (int i = 0; i < limite; i++) {
                String[] c = candidatos.get(i);
                listaCandidatos.add(c);
                txtNombres[i].setText(c[1]);
                txtPartidos[i].setText(c[2]);
            }
            actualizarVisibilidadSlots(limite);
        });
    }

    @Override
    public void onVotoConfirmado(String mensaje) {
        SwingUtilities.invokeLater(() -> {
            JOptionPane.showMessageDialog(this, mensaje, "Voto registrado", JOptionPane.INFORMATION_MESSAGE);
            volverAElecciones();
        });
    }

    @Override
    public void onVotoRechazado(String motivo) {
        SwingUtilities.invokeLater(() -> {
            JOptionPane.showMessageDialog(this, motivo, "Voto rechazado", JOptionPane.ERROR_MESSAGE);
            volverAElecciones();
        });
    }

    @Override
    public void onErrorConexion(String error) {
        SwingUtilities.invokeLater(() -> {
            JOptionPane.showMessageDialog(this, "Error de conexión con el servidor: " + error,
                    "Error de red", JOptionPane.ERROR_MESSAGE);
            if (usuarioTCP != null) {
                usuarioTCP.desconectar();
            }
            if (frmUsuario != null) {
                frmUsuario.dispose();
            }
            new FrmLogin().setVisible(true);
            this.dispose();
        });
    }


    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton btnVolver;
    private javax.swing.JButton btnVotar1;
    private javax.swing.JButton btnVotar2;
    private javax.swing.JButton btnVotar3;
    private javax.swing.JButton btnVotar4;
    private javax.swing.JLabel lblNombre1;
    private javax.swing.JLabel lblNombre2;
    private javax.swing.JLabel lblNombre3;
    private javax.swing.JLabel lblNombre4;
    private javax.swing.JLabel lblPartido1;
    private javax.swing.JLabel lblPartido2;
    private javax.swing.JLabel lblPartido3;
    private javax.swing.JLabel lblPartido4;
    private javax.swing.JTextField txtNombre1;
    private javax.swing.JTextField txtNombre2;
    private javax.swing.JTextField txtNombre3;
    private javax.swing.JTextField txtNombre4;
    private javax.swing.JTextField txtPartido1;
    private javax.swing.JTextField txtPartido2;
    private javax.swing.JTextField txtPartido3;
    private javax.swing.JTextField txtPartido4;
    // End of variables declaration//GEN-END:variables
}