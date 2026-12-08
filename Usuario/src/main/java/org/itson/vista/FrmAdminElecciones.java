/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/GUIForms/JFrame.java to edit this template
 */
package org.itson.vista;

import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Vector;
import javax.swing.JOptionPane;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableModel;
import listener.ListenerServidor;
import org.itson.UsuarioTCP;

/**
 *
 * @author tolan
 */
public class FrmAdminElecciones extends javax.swing.JFrame implements ListenerServidor {
    private int seleccion = -1;
    private FrmAdmin frmAdmin;
    private final List<String[]> listaElecciones = new ArrayList<>();
    private String tituloResultados = "";
    private DefaultTableModel modelo = new DefaultTableModel(new Object[][]{},new String[]{"Id", "Elección", "Estado", "FechaCreacion", "FechaCierre"})
        {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        
    /**
     * Creates new form FrmAdminVotaciones
     */
    public FrmAdminElecciones(FrmAdmin frmAdmin) {
        this.frmAdmin = frmAdmin;
        initComponents();
        configurarTabla();
        cargarElecciones();
    }

    private void cargarElecciones() {
        UsuarioTCP usuarioTCP = frmAdmin.getUsuarioTCP();
        if (usuarioTCP != null) {
            usuarioTCP.setListener(this);
            usuarioTCP.solicitarEleccionesAdmin();
        }
    }
    
    private void configurarTabla(){
        tblElecciones.setModel(modelo);
        tblElecciones.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tblElecciones.setRowSelectionAllowed(true);
        tblElecciones.setColumnSelectionAllowed(false);
        tblElecciones.setRowHeight(26);
        tblElecciones.getTableHeader().setReorderingAllowed(false);
        tblElecciones.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent evt) {
                int fila = tblElecciones.getSelectedRow();
                if (fila >= 0 && fila < listaElecciones.size()) {
                    seleccion = tblElecciones.getSelectedRow();
                }
            }
        });
    }
    
    private String[] getEleccionSeleccionada() {
        int filaVista = tblElecciones.getSelectedRow();
        if (filaVista == -1) {
            return null;
        }
        int filaModelo = tblElecciones.convertRowIndexToModel(filaVista);
        if (filaModelo < 0 || filaModelo >= listaElecciones.size()) {
            return null;
        }
        return listaElecciones.get(filaModelo);
    }

    @Override
    public void onEleccionesAdminRecibidas(List<String[]> elecciones) {
        listaElecciones.clear();
        listaElecciones.addAll(elecciones);
        modelo.setRowCount(0);
        for (String[] e : listaElecciones) {
            // e = {id, titulo, estado, fechaCreacion, fechaCierre}
            modelo.addRow(new Object[]{e[0], e[1], e[2], e[3], e[4]});
        }
        seleccion = -1;
    }

    @Override
    public void onCandidatosAdminRecibidos(List<String[]> candidatos) {
        if (candidatos.isEmpty()) {
            JOptionPane.showMessageDialog(this, "La elección \"" + tituloResultados + "\" no tiene candidatos registrados.",
                    "Resultados", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        StringBuilder sb = new StringBuilder("Candidatos de \"" + tituloResultados + "\":\n\n");
        for (String[] c : candidatos) {
            // c = {nombre, apellidoPaterno, apellidoMaterno}
            sb.append("• ").append(c[0]).append(" ").append(c[1]);
            if (!c[2].isBlank()) {
                sb.append(" ").append(c[2]);
            }
            sb.append("\n");
        }
        JOptionPane.showMessageDialog(this, sb.toString(), "Resultados", JOptionPane.INFORMATION_MESSAGE);
    }

    @Override
    public void onOperacionAdminExitosa(String mensaje) {
        JOptionPane.showMessageDialog(this, mensaje, "Elección finalizada", JOptionPane.INFORMATION_MESSAGE);
        btnTerminar.setEnabled(true);
        cargarElecciones();
    }

    @Override
    public void onOperacionAdminFallida(String motivo) {
        JOptionPane.showMessageDialog(this, motivo, "Error", JOptionPane.ERROR_MESSAGE);
        btnTerminar.setEnabled(true);
    }

    @Override
    public void onErrorConexion(String error) {
        JOptionPane.showMessageDialog(this, "Error de conexión con el servidor: " + error, "Error de red", JOptionPane.ERROR_MESSAGE);
        frmAdmin.dispose();
        new FrmLogin().setVisible(true);
        this.dispose();
    }
    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */
    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        jScrollPane1 = new javax.swing.JScrollPane();
        tblElecciones = new javax.swing.JTable();
        btnVolver = new javax.swing.JButton();
        btnTerminar = new javax.swing.JButton();
        btnResultados = new javax.swing.JButton();

        setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);
        setMaximumSize(new java.awt.Dimension(578, 409));
        setMinimumSize(new java.awt.Dimension(578, 409));
        setPreferredSize(new java.awt.Dimension(578, 409));

        tblElecciones.setModel(new javax.swing.table.DefaultTableModel(
            new Object [][] {
                {null, null, null, null, null}
            },
            new String [] {
                "Id", "Elección", "Estado", "FechaCreacion", "FechaCierre"
            }
        ) {
            Class[] types = new Class [] {
                java.lang.Object.class, java.lang.String.class, java.lang.Object.class, java.lang.Object.class, java.lang.Object.class
            };
            boolean[] canEdit = new boolean [] {
                false, true, true, false, true
            };

            public Class getColumnClass(int columnIndex) {
                return types [columnIndex];
            }

            public boolean isCellEditable(int rowIndex, int columnIndex) {
                return canEdit [columnIndex];
            }
        });
        tblElecciones.setColumnSelectionAllowed(true);
        tblElecciones.getTableHeader().setReorderingAllowed(false);
        jScrollPane1.setViewportView(tblElecciones);
        tblElecciones.getColumnModel().getSelectionModel().setSelectionMode(javax.swing.ListSelectionModel.SINGLE_SELECTION);
        if (tblElecciones.getColumnModel().getColumnCount() > 0) {
            tblElecciones.getColumnModel().getColumn(0).setResizable(false);
            tblElecciones.getColumnModel().getColumn(0).setPreferredWidth(20);
            tblElecciones.getColumnModel().getColumn(1).setResizable(false);
            tblElecciones.getColumnModel().getColumn(2).setResizable(false);
            tblElecciones.getColumnModel().getColumn(2).setPreferredWidth(40);
            tblElecciones.getColumnModel().getColumn(3).setResizable(false);
            tblElecciones.getColumnModel().getColumn(4).setResizable(false);
        }

        btnVolver.setText("Volver");
        btnVolver.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnVolverActionPerformed(evt);
            }
        });

        btnTerminar.setText("Terminar Votación");
        btnTerminar.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnTerminarActionPerformed(evt);
            }
        });

        btnResultados.setText("Ver Resultados");
        btnResultados.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnResultadosActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(getContentPane());
        getContentPane().setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addGap(37, 37, 37)
                .addComponent(btnVolver)
                .addGap(90, 90, 90)
                .addComponent(btnResultados)
                .addGap(50, 50, 50)
                .addComponent(btnTerminar)
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, layout.createSequentialGroup()
                .addContainerGap(28, Short.MAX_VALUE)
                .addComponent(jScrollPane1, javax.swing.GroupLayout.PREFERRED_SIZE, 466, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(22, 22, 22))
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, layout.createSequentialGroup()
                .addContainerGap(14, Short.MAX_VALUE)
                .addComponent(jScrollPane1, javax.swing.GroupLayout.PREFERRED_SIZE, 355, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(btnTerminar)
                    .addComponent(btnResultados)
                    .addComponent(btnVolver))
                .addGap(35, 35, 35))
        );

        pack();
    }// </editor-fold>//GEN-END:initComponents

    private void btnVolverActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnVolverActionPerformed
        frmAdmin.setVisible(true);
        this.dispose();
    }//GEN-LAST:event_btnVolverActionPerformed

    private void btnTerminarActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnTerminarActionPerformed
        String[] eleccion = getEleccionSeleccionada();
        if (eleccion == null) {
            JOptionPane.showMessageDialog(this, "Selecciona una elección de la tabla.", "Sin selección", JOptionPane.WARNING_MESSAGE);
            return;
        }
        if ("FINALIZADA".equalsIgnoreCase(eleccion[2])) {
            JOptionPane.showMessageDialog(this, "Esta elección ya está finalizada.", "Aviso", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        int confirmar = JOptionPane.showConfirmDialog(this,
                "¿Deseas finalizar la elección \"" + eleccion[1] + "\"?\nYa no se podrá votar en ella.",
                "Confirmar", JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE);
        if (confirmar != JOptionPane.YES_OPTION) {
            return;
        }
        UsuarioTCP usuarioTCP = frmAdmin.getUsuarioTCP();
        if (usuarioTCP == null) {
            return;
        }
        btnTerminar.setEnabled(false);
        usuarioTCP.setListener(this);
        usuarioTCP.finalizarEleccion(eleccion[0]);
    }//GEN-LAST:event_btnTerminarActionPerformed

    private void btnResultadosActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnResultadosActionPerformed
        // TODO add your handling code here:
        String[] eleccion = getEleccionSeleccionada();
        if (eleccion == null) {
            JOptionPane.showMessageDialog(this, "Selecciona una elección de la tabla.", "Sin selección", JOptionPane.WARNING_MESSAGE);
            return;
        }
        UsuarioTCP usuarioTCP = frmAdmin.getUsuarioTCP();
        if (usuarioTCP == null) {
            return;
        }
        tituloResultados = eleccion[1];
        usuarioTCP.setListener(this);
        usuarioTCP.solicitarCandidatosAdmin(eleccion[0]);
    }//GEN-LAST:event_btnResultadosActionPerformed

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton btnResultados;
    private javax.swing.JButton btnTerminar;
    private javax.swing.JButton btnVolver;
    private javax.swing.JScrollPane jScrollPane1;
    private javax.swing.JTable tblElecciones;
    // End of variables declaration//GEN-END:variables
}
