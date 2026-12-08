/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package org.itson;

import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.util.Vector;
import javax.swing.table.DefaultTableModel;

/**
 *
 * @author tolan
 */
public class Tabla {
    public static DefaultTableModel construirModelo(ResultSet rs) throws SQLException {
    ResultSetMetaData meta = rs.getMetaData();
    int n = meta.getColumnCount();

    Vector<String> nombres = new Vector<>();
    for (int i = 1; i <= n; i++) {
        nombres.add(meta.getColumnLabel(i)); // respeta los alias del SELECT
    }

    Vector<Vector<Object>> filas = new Vector<>();
    while (rs.next()) {
        Vector<Object> fila = new Vector<>();
        for (int i = 1; i <= n; i++) {
            fila.add(rs.getObject(i));
        }
        filas.add(fila);
    }

    return new DefaultTableModel(filas, nombres) {
        @Override
        public boolean isCellEditable(int fila, int col) {
            return false; // solo lectura
        }
    };
}
}
