package org.filadh.fiji.results;

import ij.measure.ResultsTable;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.swing.SwingUtilities;
import org.filadh.fiji.ui.CsvDisplay;

public final class MeasurementTable {
    private final List<String> columns;
    private final List<List<Object>> rows = new ArrayList<List<Object>>();

    public MeasurementTable(String ... stringArray) {
        if (stringArray == null || stringArray.length == 0) {
            throw new IllegalArgumentException("At least one column is required");
        }
        ArrayList<String> arrayList = new ArrayList<String>();
        for (String string : stringArray) {
            if (string == null || string.trim().isEmpty()) {
                throw new IllegalArgumentException("Column names cannot be empty");
            }
            arrayList.add(string);
        }
        this.columns = Collections.unmodifiableList(arrayList);
    }

    public void addRow(Object ... objectArray) {
        if (objectArray == null || objectArray.length != this.columns.size()) {
            throw new IllegalArgumentException("Expected " + this.columns.size() + " values, received " + (objectArray == null ? 0 : objectArray.length));
        }
        ArrayList arrayList = new ArrayList(objectArray.length);
        Collections.addAll(arrayList, objectArray);
        this.rows.add(arrayList);
    }

    public int size() {
        return this.rows.size();
    }

    public List<String> columns() {
        return this.columns;
    }

    public List<List<Object>> rows() {
        return Collections.unmodifiableList(this.rows);
    }

    public synchronized MeasurementTable selectColumns(Collection<String> collection) {
        ArrayList<Integer> arrayList = new ArrayList<Integer>();
        ArrayList<String> arrayList2 = new ArrayList<String>();
        if (collection != null) {
            for (int i = 0; i < this.columns.size(); ++i) {
                if (!collection.contains(this.columns.get(i))) continue;
                arrayList.add(i);
                arrayList2.add(this.columns.get(i));
            }
        }
        if (arrayList2.isEmpty()) {
            return null;
        }
        MeasurementTable measurementTable = new MeasurementTable(arrayList2.toArray(new String[arrayList2.size()]));
        for (List<Object> list : this.rows) {
            Object[] objectArray = new Object[arrayList.size()];
            for (int i = 0; i < arrayList.size(); ++i) {
                objectArray[i] = list.get((Integer)arrayList.get(i));
            }
            measurementTable.addRow(objectArray);
        }
        return measurementTable;
    }

    public synchronized void retainIds(String string, Set<Integer> set) {
        int n = this.columns.indexOf(string);
        if (n < 0) {
            return;
        }
        for (int i = this.rows.size() - 1; i >= 0; --i) {
            int n2;
            Object object = this.rows.get(i).get(n);
            int n3 = n2 = object instanceof Number ? ((Number)object).intValue() : MeasurementTable.parseInt(object);
            if (set != null && set.contains(n2)) continue;
            this.rows.remove(i);
        }
    }

    public synchronized void updateById(String string, int n, Map<String, Object> map) {
        int n2 = this.columns.indexOf(string);
        if (n2 < 0 || map == null) {
            return;
        }
        for (List<Object> list : this.rows) {
            int n3;
            Object object = list.get(n2);
            int n4 = n3 = object instanceof Number ? ((Number)object).intValue() : MeasurementTable.parseInt(object);
            if (n3 != n) continue;
            for (Map.Entry<String, Object> entry : map.entrySet()) {
                int n5 = this.columns.indexOf(entry.getKey());
                if (n5 < 0) continue;
                list.set(n5, entry.getValue());
            }
            return;
        }
    }

    public synchronized Object valueById(String string, int n, String string2) {
        int n2 = this.columns.indexOf(string);
        int n3 = this.columns.indexOf(string2);
        if (n2 < 0 || n3 < 0) {
            return null;
        }
        for (List<Object> list : this.rows) {
            Object object = list.get(n2);
            int n4 = object instanceof Number ? ((Number)object).intValue() : MeasurementTable.parseInt(object);
            if (n4 != n) continue;
            return list.get(n3);
        }
        return null;
    }

    private static int parseInt(Object object) {
        try {
            return Integer.parseInt(String.valueOf(object));
        }
        catch (RuntimeException runtimeException) {
            return -1;
        }
    }

    public synchronized ResultsTable toResultsTable() {
        ResultsTable resultsTable = new ResultsTable();
        for (int i = 0; i < this.rows.size(); ++i) {
            List<Object> list = this.rows.get(i);
            resultsTable.incrementCounter();
            for (int j = 0; j < this.columns.size(); ++j) {
                Object object = list.get(j);
                String string = this.columns.get(j);
                if (object instanceof Number) {
                    resultsTable.addValue(string, ((Number)object).doubleValue());
                    continue;
                }
                resultsTable.setValue(string, i, object == null ? "" : String.valueOf(object));
            }
        }
        return resultsTable;
    }

    public void show(String string) {
        SwingUtilities.invokeLater(() -> CsvDisplay.show(this.toResultsTable(), string));
    }

    public synchronized void saveCsv(File file) {
        if (file == null) {
            throw new IllegalArgumentException("CSV destination is required");
        }
        File file2 = file.getParentFile();
        if (file2 != null && !file2.exists() && !file2.mkdirs()) {
            throw new IllegalStateException("Could not create CSV directory:\n" + file2.getAbsolutePath());
        }
        try (BufferedWriter bufferedWriter = new BufferedWriter(new OutputStreamWriter((OutputStream)new FileOutputStream(file), StandardCharsets.UTF_8));){
            MeasurementTable.writeCsvRow(bufferedWriter, new ArrayList<String>(this.columns));
            for (List<Object> list : this.rows) {
                MeasurementTable.writeCsvRow(bufferedWriter, list);
            }
        }
        catch (IOException iOException) {
            throw new IllegalStateException("Could not save CSV:\n" + file.getAbsolutePath(), iOException);
        }
    }

    private static void writeCsvRow(BufferedWriter bufferedWriter, List<?> list) throws IOException {
        for (int i = 0; i < list.size(); ++i) {
            if (i > 0) {
                bufferedWriter.write(44);
            }
            bufferedWriter.write(MeasurementTable.csvValue(list.get(i)));
        }
        bufferedWriter.newLine();
    }

    private static String csvValue(Object object) {
        if (object == null) {
            return "";
        }
        if (object instanceof Number || object instanceof Boolean) {
            return String.valueOf(object);
        }
        String string = String.valueOf(object);
        boolean bl = string.indexOf(44) >= 0 || string.indexOf(34) >= 0 || string.indexOf(10) >= 0 || string.indexOf(13) >= 0;
        boolean bl2 = bl;
        if (!bl) {
            return string;
        }
        return "\"" + string.replace("\"", "\"\"") + "\"";
    }
}

