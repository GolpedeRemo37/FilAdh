package org.filadh.fiji.ui;

import java.awt.*;
import javax.swing.*;

/** Native toggle model, keyboard focus and accessibility, with an explicit ON/OFF state. */
public final class AnalysisSwitch extends JToggleButton {
    private final String analysis;
    public AnalysisSwitch(String analysis) {
        super("ON",true);this.analysis=analysis;
        setIcon(new SwitchIcon());setIconTextGap(6);setMargin(new Insets(1,5,1,5));
        setPreferredSize(new Dimension(102,32));
        getAccessibleContext().setAccessibleName(analysis+" analysis");
        addItemListener(e->refresh());refresh();
    }
    private void refresh(){setText(isSelected()?"ON":"OFF");setToolTipText(analysis+" analysis is "+(isSelected()?"ON. Click to exclude it from the run.":"OFF. Click to include it in the run."));}
    private static final class SwitchIcon implements Icon {
        public int getIconWidth(){return 36;}public int getIconHeight(){return 20;}
        public void paintIcon(Component c,Graphics g,int x,int y){Graphics2D p=(Graphics2D)g.create();try{p.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);boolean on=((AbstractButton)c).isSelected();p.setColor(!c.isEnabled()?new Color(170,170,170):on?new Color(30,138,84):new Color(100,108,116));p.fillRoundRect(x,y,36,20,20,20);p.setColor(Color.WHITE);p.fillOval(x+(on?18:2),y+2,16,16);}finally{p.dispose();}}
    }
}
