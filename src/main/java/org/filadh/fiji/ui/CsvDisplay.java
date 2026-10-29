package org.filadh.fiji.ui;

import ij.measure.ResultsTable;
import javax.swing.JCheckBox;

public final class CsvDisplay {
    public static final JCheckBox CHECKBOX = new JCheckBox("<html>Display CSV<br>tables</html>", true);

    private CsvDisplay() {
    }

    public static void show(ResultsTable resultsTable, String string) {
        if (CHECKBOX.isSelected()) {
            resultsTable.show(string);
        }
    }

    static {
        CHECKBOX.setToolTipText("Open the measurement tables as Fiji Results windows. Saved CSV files are not affected.");
    }
}

