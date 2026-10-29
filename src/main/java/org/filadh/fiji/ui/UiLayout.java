package org.filadh.fiji.ui;

import java.awt.*;
import javax.swing.*;

/** Shared proportions and scrolling for the plugin's own Swing windows. */
public final class UiLayout {
    private UiLayout() {}
    public static JPanel actionRow(JButton run,JButton pause,JProgressBar progress){
        JPanel row=new JPanel(null){
            public Dimension getPreferredSize(){return new Dimension(600,34);}
            public Dimension getMinimumSize(){return new Dimension(420,34);}
            public void doLayout(){int available=Math.max(0,getWidth()-8),button=available/5,h=getHeight();run.setBounds(0,0,button,h);pause.setBounds(button+4,0,button,h);progress.setBounds(button*2+8,0,available-button*2,h);}
        };
        for(JButton button:new JButton[]{run,pause})button.setMargin(new Insets(2,8,2,8));
        progress.setMinimumSize(new Dimension(80,30));row.add(run);row.add(pause);row.add(progress);
        return row;
    }
    public static JPanel actionRow(JButton run,JButton pause,JButton stop,JProgressBar progress){
        JPanel row=new JPanel(null){public Dimension getPreferredSize(){return new Dimension(600,34);}public Dimension getMinimumSize(){return new Dimension(420,34);}public void doLayout(){int available=Math.max(0,getWidth()-12),button=available/5,half=(button-4)/2,h=getHeight();run.setBounds(0,0,button,h);pause.setBounds(button+4,0,half,h);stop.setBounds(button+8+half,0,button-half-4,h);progress.setBounds(button*2+12,0,available-button*2,h);}};
        for(JButton b:new JButton[]{run,pause,stop}){b.setMargin(new Insets(2,4,2,4));row.add(b);}row.add(progress);return row;
    }
    public static void styleScrollPane(JScrollPane pane){
        if(Boolean.TRUE.equals(pane.getClientProperty("FilAdh.ScrollStyle")))return;
        pane.putClientProperty("FilAdh.ScrollStyle",Boolean.TRUE);
        JScrollBar vertical=pane.getVerticalScrollBar();vertical.setUnitIncrement(24);vertical.setPreferredSize(new Dimension(18,48));
        vertical.setUI(new javax.swing.plaf.basic.BasicScrollBarUI(){
            protected void configureScrollBarColors(){thumbColor=new Color(48,97,143);thumbDarkShadowColor=new Color(28,63,98);thumbHighlightColor=new Color(135,174,208);thumbLightShadowColor=new Color(86,133,174);trackColor=new Color(240,245,250);trackHighlightColor=new Color(214,227,240);}
            protected Dimension getMinimumThumbSize(){return new Dimension(16,36);}
        });
        vertical.setBorder(BorderFactory.createLineBorder(new Color(118,140,160)));
    }
}
