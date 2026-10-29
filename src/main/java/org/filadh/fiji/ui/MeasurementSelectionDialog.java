package org.filadh.fiji.ui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.swing.AbstractButton;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import org.filadh.fiji.results.MeasurementColumns;

public final class MeasurementSelectionDialog {
    private MeasurementSelectionDialog() {
    }

    public static JPanel createPanel(List<String> list) {
        AbstractButton abstractButton;
        LinkedHashMap<String, AbstractButton> linkedHashMap = new LinkedHashMap<String, AbstractButton>();
        JPanel jPanel = new JPanel(new GridBagLayout());
        GridBagConstraints gridBagConstraints = new GridBagConstraints();
        gridBagConstraints.gridy = 0;
        gridBagConstraints.insets = new Insets(3, 5, 3, 10);
        gridBagConstraints.anchor = 17;
        MeasurementSelectionDialog.addHeader(jPanel, gridBagConstraints, 0, "CSV column");
        MeasurementSelectionDialog.addHeader(jPanel, gridBagConstraints, 1, "FA");
        MeasurementSelectionDialog.addHeader(jPanel, gridBagConstraints, 2, "SF");
        MeasurementSelectionDialog.addHeader(jPanel, gridBagConstraints, 3, "Classification");
        MeasurementSelectionDialog.addHeader(jPanel, gridBagConstraints, 4, "Description");
        gridBagConstraints.gridy = 1;
        for (Map.Entry<String, String> object2 : MeasurementColumns.definitions().entrySet()) {
            abstractButton = new JCheckBox(object2.getKey(), list != null && list.contains(object2.getKey()));
            linkedHashMap.put(object2.getKey(), abstractButton);
            gridBagConstraints.gridx = 0;
            gridBagConstraints.weightx = 0.0;
            gridBagConstraints.fill = 0;
            gridBagConstraints.anchor = 17;
            jPanel.add((Component)abstractButton, gridBagConstraints);
            MeasurementSelectionDialog.addAvailability(jPanel, gridBagConstraints, 1, MeasurementColumns.appearsInFocalAdhesions(object2.getKey()), "Focal Adhesions");
            MeasurementSelectionDialog.addAvailability(jPanel, gridBagConstraints, 2, MeasurementColumns.appearsInActinFilaments(object2.getKey()), "Actin Filaments");
            MeasurementSelectionDialog.addAvailability(jPanel, gridBagConstraints, 3, MeasurementColumns.appearsInClassification(object2.getKey()), "Classification");
            gridBagConstraints.gridx = 4;
            gridBagConstraints.weightx = 1.0;
            gridBagConstraints.fill = 2;
            gridBagConstraints.anchor = 17;
            String description=object2.getValue().replace("&","&amp;").replace("<","&lt;").replace(">","&gt;");
            int descriptionWidth=Math.max(220,Math.min(450,java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds().width-800));
            jPanel.add((Component)new JLabel("<html><div style='width:"+descriptionWidth+"px'>"+description+"</div></html>"), gridBagConstraints);
            ++gridBagConstraints.gridy;
        }
        JPanel jPanel2 = new JPanel(new FlowLayout(0));
        JButton jButton = new JButton("Select all");
        abstractButton = new JButton("Unselect all");
        jButton.addActionListener(actionEvent -> MeasurementSelectionDialog.setAll(linkedHashMap, true));
        abstractButton.addActionListener(actionEvent -> MeasurementSelectionDialog.setAll(linkedHashMap, false));
        jPanel2.add(jButton);
        jPanel2.add(abstractButton);
        JPanel jPanel3 = new JPanel(new BorderLayout(6, 6));
        jPanel3.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));
        jPanel3.add((Component)new JLabel("Choose retained CSV columns. Green ticks show which output table contains each field:"), "North");
        JScrollPane jScrollPane = new JScrollPane(jPanel);
        java.awt.Rectangle screen=java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        jScrollPane.setPreferredSize(new Dimension(Math.min(1180,screen.width-120), Math.min(620,screen.height-230)));
        org.filadh.fiji.FilAdhPlugin.largeFont(jPanel3);
        jPanel3.add((Component)jScrollPane, "Center");
        jPanel3.add((Component)jPanel2, "South");
        org.filadh.fiji.FilAdhPlugin.largeFont(jPanel3);
        jPanel3.putClientProperty("FilAdh.Columns",linkedHashMap);
        return jPanel3;
    }
    @SuppressWarnings("unchecked")
    public static List<String> show(Component component,List<String> selected) {
        JPanel panel=createPanel(selected);
        if(JOptionPane.showConfirmDialog(component,panel,"CSV measurement columns",JOptionPane.OK_CANCEL_OPTION,JOptionPane.PLAIN_MESSAGE)!=JOptionPane.OK_OPTION)return null;
        Map<String,AbstractButton> choices=(Map<String,AbstractButton>)panel.getClientProperty("FilAdh.Columns");
        List<String> kept=new ArrayList<String>();for(Map.Entry<String,AbstractButton> e:choices.entrySet())if(e.getValue().isSelected())kept.add(e.getKey());return kept;
    }

    private static void setAll(Map<String, AbstractButton> map, boolean bl) {
        for (AbstractButton jCheckBox : map.values()) {
            jCheckBox.setSelected(bl);
        }
    }

    private static void addHeader(JPanel jPanel, GridBagConstraints gridBagConstraints, int n, String string) {
        JLabel jLabel = new JLabel(string, n >= 1 && n <= 3 ? 0 : 2);
        Font font = jLabel.getFont();
        if (font != null) {
            jLabel.setFont(font.deriveFont(1));
        }
        gridBagConstraints.gridx = n;
        gridBagConstraints.weightx = n == 4 ? 1.0 : 0.0;
        gridBagConstraints.fill = n == 4 ? 2 : 0;
        gridBagConstraints.anchor = n >= 1 && n <= 3 ? 10 : 17;
        jPanel.add((Component)jLabel, gridBagConstraints);
    }

    private static void addAvailability(JPanel jPanel, GridBagConstraints gridBagConstraints, int n, boolean bl, String string) {
        JLabel jLabel = new JLabel(bl ? "\u2713" : "", 0);
        jLabel.setPreferredSize(new Dimension(n == 3 ? 120 : 58, 24));
        if (bl) {
            jLabel.setForeground(new Color(0, 145, 70));
            Font font = jLabel.getFont();
            if (font != null) {
                jLabel.setFont(font.deriveFont(1, Math.max(18.0f, font.getSize2D())));
            }
            jLabel.setToolTipText("Included in " + string + " CSV output");
        }
        gridBagConstraints.gridx = n;
        gridBagConstraints.weightx = 0.0;
        gridBagConstraints.fill = 0;
        gridBagConstraints.anchor = 10;
        jPanel.add((Component)jLabel, gridBagConstraints);
    }
}

