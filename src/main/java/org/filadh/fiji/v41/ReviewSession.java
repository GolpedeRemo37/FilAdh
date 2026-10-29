package org.filadh.fiji.v41;

import ij.*;
import ij.gui.*;
import ij.plugin.ContrastEnhancer;
import ij.plugin.frame.RoiManager;
import org.filadh.fiji.results.MeasurementTable;
import java.awt.*;
import java.awt.event.*;
import java.io.File;
import java.util.*;
import java.util.List;
import java.util.concurrent.*;
import javax.swing.*;
import javax.swing.table.AbstractTableModel;

/** ImageJ owns the ROI Manager, image windows, overlays and results windows. */
public final class ReviewSession implements AutoCloseable {
    private boolean disposed;
    private static ImageListener imageListener;
    public final ImagePlus source;
    String exportName; File exportPath; int exportSeries=1,exportSeriesCount=1,exportChannel=1;
    public final File folder;
    public final boolean allowDeletion;
    public final List<PlaneResult> planes=new ArrayList<PlaneResult>();
    public final ReviewEditor editor=new ReviewEditor(this);
    private final Overlay baseOverlay;
    private final String key=UUID.randomUUID().toString().substring(0,8);
    private JFrame classFrame;
    private ClassRows classRows;
    private JTable classTable;
    private boolean selectingClass;
    private final JLabel selectionStatus=new JLabel("Click a label or a table row to highlight the object.");
    private final JLabel saveStatus=new JLabel("Changes to CSV, TIFF and ROI ZIP are saved automatically.");
    private long revision=0;
    private PlaneResult displayed;
    private final Set<ij.text.TextWindow> tableWindows=new LinkedHashSet<ij.text.TextWindow>();
    private final Map<String,ij.text.TextWindow> tableByRole=new HashMap<String,ij.text.TextWindow>();
    private ImagePlus faViewer,sfViewer,classViewer;
    private final Set<ImagePlus> shownViewers=Collections.newSetFromMap(new IdentityHashMap<ImagePlus,Boolean>());
    private int overlayC,overlayZ,overlayT;
    private static final ScheduledThreadPoolExecutor SAVER=new ScheduledThreadPoolExecutor(1,r->{Thread t=new Thread(r,"FilAdh autosave");t.setDaemon(true);return t;});
    static { SAVER.setRemoveOnCancelPolicy(true); }
    private ScheduledFuture<?> pending;
    private static final List<ReviewSession> SESSIONS=new ArrayList<ReviewSession>();
    private static ReviewSession active;
    private static RoiManager manager;
    private static javax.swing.Timer watcher;
    private static boolean updating=false;
    private static boolean managerClosed;
    private static final Set<RoiManager> observedManagers=Collections.newSetFromMap(new WeakHashMap<RoiManager,Boolean>());
    public ReviewSession(ImagePlus source,File folder) {this(source,folder,true);}
    public ReviewSession(ImagePlus source,File folder,boolean allowDeletion) {
        this.allowDeletion=allowDeletion;this.source=source; this.folder=folder;
        baseOverlay=new Overlay();
        if(source.getOverlay()!=null)for(Roi r:source.getOverlay())if(r.getProperty("FilAdh.ID")==null)baseOverlay.add((Roi)r.clone());
    }
    public String key() { return key; }
    public static boolean isReviewed(ImagePlus image){synchronized(SESSIONS){for(ReviewSession session:SESSIONS)if(session.matches(image))return true;}return false;}
    public synchronized void add(PlaneResult p) { planes.add(p); revision++; }
    public synchronized void save() {
        if(disposed||planes.isEmpty())return;
        sourceOverlay();
        AtomicFiles.tiff(source,new File(folder,"Original_with_ROIs.tif"),storedOverlay());
        List<Roi> combined=new ArrayList<Roi>(); for(PlaneResult p:planes) combined.addAll(p.rois.values());
        AtomicFiles.rois(combined,new File(folder,"All_ROIs.zip"));
        if(exportName==null){exportName=source.getTitle();PlaneResult first=planes.get(0);exportChannel=first.sfChannel>0?first.sfChannel:Math.max(1,first.faChannel);}
        OutputBundle.save(this);
    }
    public synchronized void saveSoon() {
        if(disposed)return;
        if(pending!=null) pending.cancel(false);
        saveStatus.setText("Saving CSV, TIFF and ROI ZIP...");
        pending=SAVER.schedule(()->{
            try {long saved; synchronized(this){save();saved=revision;AtomicFiles.text(new File(folder,"review_status.json"),"{\"status\":\"saved\",\"revision\":"+saved+"}");} SwingUtilities.invokeLater(()->{if(revision==saved)saveStatus.setText("Saved - CSV, TIFF and ROI ZIP (revision "+saved+")");});}
            catch(Throwable e) {
                IJ.log("FilAdh AUTOSAVE FAILED: "+e+". Destination: "+folder);
                SwingUtilities.invokeLater(()->{saveStatus.setText("SAVE FAILED - "+e.getMessage());IJ.showStatus("FilAdh: autosave failed; see Log");});
            }
        },400,TimeUnit.MILLISECONDS);
    }
    public synchronized void sourceOverlay() {
        source.setProp("FilAdh.LockOverlay","true");
        Overlay overlay=baseOverlay.duplicate();
        for(PlaneResult p:planes)if(p.z==source.getZ()&&p.t==source.getT())for(Map.Entry<String,Roi> entry:p.rois.entrySet()){Roi r=entry.getValue();if(p.faNames.contains(entry.getKey())&&(p.faChannel==0||p.faChannel==p.sfChannel))continue;if(r.getCPosition()==source.getC())overlay.add((Roi)r.clone());}
        overlay.selectable(false); overlay.setDraggable(false);
        boolean previous=updating;updating=true;try{source.setOverlay(editor.decorate(overlay,source));overlayC=source.getC();overlayZ=source.getZ();overlayT=source.getT();}finally{updating=previous;}
    }
    private Overlay storedOverlay(){Overlay overlay=baseOverlay.duplicate();for(PlaneResult p:planes)for(Map.Entry<String,Roi> entry:p.rois.entrySet()){if(p.faNames.contains(entry.getKey())&&(p.faChannel==0||p.faChannel==p.sfChannel))continue;overlay.add((Roi)entry.getValue().clone());}overlay.selectable(false);overlay.setDraggable(false);return overlay;}
    public void repaintSelection(){sourceOverlay();for(PlaneResult p:planes)for(ImagePlus i:new ImagePlus[]{p.faLabels,p.sfLabels,p.classImage})if(i!=null){i.setOverlay(editor.decorate(i.getOverlay(),i));i.updateAndDraw();}refreshViewers(false);}
    public void reviewStatus(String text){selectionStatus.setText(text);IJ.showStatus("FilAdh: "+text);}
    public synchronized void changed(String message){revision++;sourceOverlay();refreshManager();if(classRows!=null){selectingClass=true;try{classRows.refresh();editor.restoreTableSelection();}finally{selectingClass=false;}}showTables();repaintSelection();reviewStatus(message);saveSoon();}
    public static ReviewEditor editorForComponent(Component component){if(active==null)return null;for(Component c=component;c!=null;c=c.getParent()){if(c==manager)return active.editor;synchronized(SESSIONS){for(ReviewSession s:SESSIONS)if(c==s.classFrame||c instanceof ij.text.TextWindow&&((Frame)c).getTitle().startsWith("FilAdh "+s.key+" "))return s.editor;}}return null;}
    public static boolean canUndoCurrent(){return active!=null&&active.editor.canUndo();}
    public static boolean canRedoCurrent(){return active!=null&&active.editor.canRedo();}
    public static boolean undoCurrent(){synchronizeNow();return active!=null&&active.editor.undo();}
    public static boolean redoCurrent(){return active!=null&&active.editor.redo();}
    public static void showRoiManager(){managerClosed=false;if(active!=null){activate(active);if(manager!=null&&!Boolean.getBoolean("filadh.layoutTest"))manager.setVisible(true);}else if(!Boolean.getBoolean("filadh.layoutTest")){RoiManager rm=RoiManager.getInstance();if(rm==null)rm=new RoiManager();rm.setVisible(true);}}
    private static void managerWasClosed(RoiManager closed){if(manager==closed){managerClosed=true;manager=null;}}
    private static void observeManager(final RoiManager rm){if(rm==null||!observedManagers.add(rm))return;rm.addWindowListener(new WindowAdapter(){public void windowClosing(WindowEvent e){managerWasClosed(rm);}public void windowClosed(WindowEvent e){managerWasClosed(rm);}});}
    public void restoreManagerSelection(){if(active!=this||manager==null)return;Set<String> keys=editor.selectedKeys();List<Integer> indices=new ArrayList<Integer>();Roi[] entries=manager.getRoisAsArray();for(int i=0;i<entries.length;i++)if(keys.contains(entries[i].getProperty("FilAdh.ID")))indices.add(i);int[] selected=new int[indices.size()];for(int i=0;i<selected.length;i++)selected[i]=indices.get(i);manager.setSelectedIndexes(selected);}
    public void selectClassRow(PlaneResult plane,int id){if(classRows==null||classTable==null)return;selectingClass=true;try{classTable.clearSelection();for(int row=0;row<classRows.rows.size();row++){ClassRow r=classRows.rows.get(row);if(r.plane==plane&&r.id==id){int view=classTable.convertRowIndexToView(row);classTable.setRowSelectionInterval(view,view);classTable.scrollRectToVisible(classTable.getCellRect(view,0,true));break;}}}finally{selectingClass=false;}}
    public static void enhanceDisplay(ImagePlus source) {
        int c=source.getC(),z=source.getZ(),t=source.getT();
        if(source instanceof CompositeImage) ((CompositeImage)source).setMode(CompositeImage.GRAYSCALE);
        for(int channel=1;channel<=source.getNChannels();channel++) {
            source.setPositionWithoutUpdate(channel,z,t);
            new ContrastEnhancer().stretchHistogram(source,.35);
        }
        source.setPosition(c,z,t); source.updateAndDraw();
    }
    public void open() {
        if(!SwingUtilities.isEventDispatchThread()) { SwingUtilities.invokeLater(this::open);return; }
        synchronized(SESSIONS) {
            if(disposed)return;
            for(ReviewSession previous:new ArrayList<>(SESSIONS))if(previous!=this&&previous.source==source)previous.close();
            if(!SESSIONS.contains(this))SESSIONS.add(this);
        }
        boolean selectedProcessed=false;for(PlaneResult p:planes)if(p.z==source.getZ()&&p.t==source.getT()){selectedProcessed=true;break;}
        if(!selectedProcessed&&!planes.isEmpty()){PlaneResult first=planes.get(0);source.setPosition(source.getC(),first.z,first.t);}
        if(!Boolean.getBoolean("filadh.layoutTest"))source.show();enhanceDisplay(source); sourceOverlay();
        editor.install(source);
        if(watcher==null) {
            imageListener=new ImageListener() {
                public void imageOpened(ImagePlus i) {}
                public void imageUpdated(ImagePlus i) {
                    if(updating) return;
                    SwingUtilities.invokeLater(()->{
                        if(active!=null && active.matches(i)){lockSelection(i);if(i==active.source&&(active.overlayC!=i.getC()||active.overlayZ!=i.getZ()||active.overlayT!=i.getT())){active.sourceOverlay();active.displayPlane();}}
                    });
                }
                public void imageClosed(ImagePlus i) {
                    // ImageJ notifies before releasing the backing pixels. Flush edits now.
                    Runnable cleanup=()->{for(ReviewSession session:new ArrayList<>(SESSIONS))if(session.source==i)session.close();};
                    if(SwingUtilities.isEventDispatchThread())cleanup.run();
                    else try{SwingUtilities.invokeAndWait(cleanup);}catch(Exception e){IJ.log("FilAdh close: "+e);}
                }
            };
            ImagePlus.addImageListener(imageListener);
            watcher=new javax.swing.Timer(250,e->tick()); watcher.start();
        }
        activate(this);
        boolean hasClasses=false;
        for(PlaneResult p:planes) {
            if(p.classImage!=null)hasClasses=true;
        }
        displayPlane();
        if(hasClasses) showClassTable();
        if(source.getWindow()!=null)source.getWindow().toFront();
    }
    /** Releases review-owned masks, listeners and history; never closes the user's source. */
    @Override public void close() {
        if(!SwingUtilities.isEventDispatchThread()){
            try{SwingUtilities.invokeAndWait(this::close);}catch(Exception e){throw new IllegalStateException("Could not close review",e);}return;
        }
        synchronized(this){
            if(disposed)return;
            if(pending!=null){pending.cancel(false);pending=null;save();}
            disposed=true;
            if(classFrame!=null){classFrame.dispose();classFrame=null;}
            closeTables();editor.dispose();closeViewers();
            if(active==this){removeManaged(this);active=null;}
            synchronized(SESSIONS){SESSIONS.remove(this);}
            for(PlaneResult plane:planes)plane.close();planes.clear();displayed=null;classRows=null;classTable=null;
            source.setOverlay(baseOverlay.size()==0?null:baseOverlay.duplicate());
            shownViewers.clear();
            if(SESSIONS.isEmpty()){
                if(watcher!=null){watcher.stop();watcher=null;}
                if(imageListener!=null){ImagePlus.removeImageListener(imageListener);imageListener=null;}
                manager=null;
            }
        }
    }
    public synchronized boolean isDisposed(){return disposed;}
    public static int sessionCount(){synchronized(SESSIONS){return SESSIONS.size();}}
    private void showTables() {
        if(active!=this||Boolean.getBoolean("filadh.layoutTest"))return;
        if(displayed==null){for(Map.Entry<String,ij.text.TextWindow> entry:tableByRole.entrySet())clearTable(entry.getKey(),entry.getValue());return;}
        PlaneResult p=displayed;
        show(p.faTable,"FA Z"+p.z+" T"+p.t,p);show(p.sfTable,"SF Z"+p.z+" T"+p.t,p);show(p.classTable,"Classes Z"+p.z+" T"+p.t,p);
    }
    private void closeTables() {
        for(ij.text.TextWindow window:new ArrayList<ij.text.TextWindow>(tableWindows)) {
            if(!window.isDisplayable())continue;
            // These native windows contain derived display copies; canonical tables/CSVs stay intact.
            window.getTextPanel().setResultsTable(null);window.close(false);
        }
        tableWindows.clear();
        tableByRole.clear();
    }
    private void displayPlane() {
        PlaneResult chosen=null;
        for(PlaneResult p:planes)if(p.z==source.getZ()&&p.t==source.getT()){chosen=p;break;}
        if(chosen==displayed)return;
        displayed=chosen;
        refreshViewers(true);
        showTables();
    }
    private void refreshViewers(boolean show) {
        if(displayed!=null) {
            if(faViewer==null&&displayed.faLabels!=null)faViewer=createViewer(displayed.faLabels,"fa");
            if(sfViewer==null&&displayed.sfLabels!=null)sfViewer=createViewer(displayed.sfLabels,"sf");
            if(classViewer==null&&displayed.classImage!=null)classViewer=createViewer(displayed.classImage,"classes");
        }
        updateViewer(faViewer,displayed==null?null:displayed.faLabels,"fa");
        updateViewer(sfViewer,displayed==null?null:displayed.sfLabels,"sf");
        updateViewer(classViewer,displayed==null?null:displayed.classImage,"classes");
        if(show&&!Boolean.getBoolean("filadh.layoutTest"))for(ImagePlus viewer:new ImagePlus[]{faViewer,sfViewer,classViewer})if(viewer!=null){if(!shownViewers.contains(viewer)){viewer.show();shownViewers.add(viewer);}editor.install(viewer);}
    }
    private ImagePlus createViewer(ImagePlus template,String role) {
        ImagePlus viewer=new ImagePlus(template.getTitle(),template.getProcessor().duplicate());
        viewer.setCalibration(template.getCalibration().copy());viewer.setLut(template.getProcessor().getLut());viewer.setDisplayRange(template.getDisplayRangeMin(),template.getDisplayRangeMax());
        viewer.setProperty("FilAdh.ResultType",role.equals("fa")?"FA_LABELS":role.equals("sf")?"SF_LABELS":"SF_CLASSES");viewer.setProperty("FilAdh.LockOverlay","true");viewer.setProperty("FilAdh.ReviewViewer",role);viewer.setProperty("FilAdh.Session",key);
        editor.install(viewer);return viewer;
    }
    private void updateViewer(ImagePlus viewer,ImagePlus template,String role) {
        if(viewer==null)return;
        boolean previous=updating;updating=true;
        try {
            ij.process.ImageProcessor target=viewer.getProcessor();
            if(template==null){target.setValue(0);target.fill();viewer.setOverlay(null);viewer.setProperty("FilAdh.NoPlane","true");viewer.setTitle((role.equals("fa")?"Focal adhesion labels":role.equals("sf")?"Actin filament labels":"Actin filament classes")+" - no result for Z"+source.getZ()+" T"+source.getT());}
            else {ij.process.ImageProcessor input=template.getProcessor();Object a=input.getPixels(),b=target.getPixels();if(a.getClass()==b.getClass()&&java.lang.reflect.Array.getLength(a)==java.lang.reflect.Array.getLength(b))System.arraycopy(a,0,b,0,java.lang.reflect.Array.getLength(a));else for(int i=0;i<source.getWidth()*source.getHeight();i++)target.setf(i,input.getf(i));target.setMinAndMax(template.getDisplayRangeMin(),template.getDisplayRangeMax());viewer.setCalibration(template.getCalibration().copy());viewer.setProperty("FilAdh.NoPlane","false");viewer.setTitle(template.getTitle());viewer.setOverlay(editor.decorate(template.getOverlay(),viewer));}
            viewer.updateAndDraw();
        } finally {updating=previous;}
    }
    private void closeViewers(){for(ImagePlus viewer:new ImagePlus[]{faViewer,sfViewer,classViewer})if(viewer!=null)viewer.close();shownViewers.clear();faViewer=sfViewer=classViewer=null;}
    public PlaneResult viewerPlane(ImagePlus image){return image==faViewer||image==sfViewer||image==classViewer?displayed:null;}
    public boolean isFaViewer(ImagePlus image){return image==faViewer;}
    public boolean isSfViewer(ImagePlus image){return image==sfViewer;}
    public boolean isClassViewer(ImagePlus image){return image==classViewer;}
    public boolean isResultViewer(ImagePlus image){return isFaViewer(image)||isSfViewer(image)||isClassViewer(image);}
    private void show(MeasurementTable table,String title,PlaneResult p) {
        String role=title.startsWith("FA ")?"FA":title.startsWith("SF ")?"SF":"Classes";
        if(table==null){ij.text.TextWindow old=tableByRole.get(role);if(old!=null)clearTable(role,old);return;}
        MeasurementTable selected=table.selectColumns(p.config.settings.selectedMeasurementColumns);
        if(selected!=null) {
            String windowTitle="FilAdh "+key+" "+role+" measurements";
            ij.measure.ResultsTable results=selected.toResultsTable();
            ij.text.TextWindow window=tableByRole.get(role);
            if(window!=null&&!window.isDisplayable()){tableByRole.remove(role);tableWindows.remove(window);window=null;}
            if(window==null){results.show(windowTitle);Frame created=WindowManager.getFrame(windowTitle);if(created instanceof ij.text.TextWindow)window=(ij.text.TextWindow)created;}
            else {window.getTextPanel().setResultsTable(results);window.getTextPanel().updateDisplay();}
            tableWindows.removeIf(previous->!previous.isDisplayable());
            if(window!=null){tableByRole.put(role,window);tableWindows.add(window);window.setTitle(windowTitle+" - Z"+p.z+" T"+p.t);window.getTextPanel().setFont(new Font(Font.SANS_SERIF,Font.PLAIN,18));if(!window.isVisible())window.setVisible(true);}
        }
    }
    private void clearTable(String role,ij.text.TextWindow window){if(!window.isDisplayable())return;window.getTextPanel().setResultsTable(new ij.measure.ResultsTable());window.getTextPanel().updateDisplay();window.setTitle("FilAdh "+key+" "+role+" measurements - no result for Z"+source.getZ()+" T"+source.getT());}
    private void showClassTable() {
        classRows=new ClassRows();
        JTable table=new JTable(classRows);classTable=table; table.setRowHeight(30); table.setAutoCreateRowSorter(true);
        JComboBox<String> classes=new JComboBox<String>(new String[]{"Dorsal","Ventral","Peripheral"});
        table.getColumnModel().getColumn(3).setCellEditor(new DefaultCellEditor(classes));
        table.getSelectionModel().addListSelectionListener(e->{
            int selected=table.getSelectedRow();
            if(selected<0 || e.getValueIsAdjusting()||selectingClass) return;
            ClassRow row=classRows.rows.get(table.convertRowIndexToModel(selected));
            for(String name:row.plane.rois.keySet())if(!row.plane.faNames.contains(name)&&row.plane.ids.get(name)==row.id){editor.select(row.plane,name,true);break;}
        });
        classFrame=new JFrame("FilAdh - filament review - "+source.getTitle());
        classFrame.setDefaultCloseOperation(WindowConstants.HIDE_ON_CLOSE);
        JPanel root=new JPanel(new BorderLayout(6,6)); root.setBorder(BorderFactory.createEmptyBorder(10,10,10,10));
        JPanel header=new JPanel();header.setLayout(new BoxLayout(header,BoxLayout.Y_AXIS));
        header.add(new JLabel("Click an object or row, then choose its class. The selection is outlined in white."));
        header.add(selectionStatus);header.add(saveStatus);
        JPanel actions=new JPanel(new FlowLayout(FlowLayout.LEFT,8,4));JButton remove=new JButton("Delete in selected area"),undo=new JButton("Undo"),redo=new JButton("Redo");
        remove.setToolTipText("Draw an area on the original image first. Deletes touching objects on that channel and plane.");remove.addActionListener(e->editor.deleteFromImage(source));undo.addActionListener(e->{synchronizeNow();editor.undo();});redo.addActionListener(e->editor.redo());if(allowDeletion)actions.add(remove);actions.add(undo);actions.add(redo);header.add(actions);
        header.add(new JLabel(allowDeletion?"Original image: draw an area, then Delete. Ctrl+Z undoes; Ctrl+Y redoes.":"Select a filament to change its class. The supplied masks are kept intact. Ctrl+Z undoes; Ctrl+Y redoes."));
        root.add(header,BorderLayout.NORTH);
        JScrollPane tableScroll=new JScrollPane(table);tableScroll.setColumnHeaderView(table.getTableHeader());table.getTableHeader().setFont(table.getFont().deriveFont(Font.BOLD,18f));root.add(tableScroll,BorderLayout.CENTER);
        JPanel legend=new JPanel(new FlowLayout(FlowLayout.LEFT,16,4));
        String[] names={"Dorsal","Ventral","Peripheral","Focal adhesions"};
        Color[] colors={new Color(0,190,190),Color.MAGENTA,Color.YELLOW,new Color(60,230,90)};
        for(int i=0;i<names.length;i++) { JLabel label=new JLabel("\u25a0 "+names[i]);label.setForeground(colors[i].darker());legend.add(label); }
        root.add(legend,BorderLayout.SOUTH);classFrame.setContentPane(root);org.filadh.fiji.FilAdhPlugin.largeFont(classFrame);classes.setFont(classes.getFont().deriveFont(18f));classFrame.setSize(1120,520);classFrame.setLocationByPlatform(true);
        root.getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(KeyStroke.getKeyStroke(KeyEvent.VK_Z,InputEvent.CTRL_DOWN_MASK),"filadh.undo");root.getActionMap().put("filadh.undo",new AbstractAction(){public void actionPerformed(ActionEvent e){synchronizeNow();editor.undo();}});
        root.getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(KeyStroke.getKeyStroke(KeyEvent.VK_Z,InputEvent.CTRL_DOWN_MASK|InputEvent.SHIFT_DOWN_MASK),"filadh.redo");root.getActionMap().put("filadh.redo",new AbstractAction(){public void actionPerformed(ActionEvent e){editor.redo();}});
        if(!Boolean.getBoolean("filadh.layoutTest"))classFrame.setVisible(true);
    }
    private final class ClassRows extends AbstractTableModel {
        final List<ClassRow> rows=new ArrayList<ClassRow>();
        ClassRows() { refresh(); }
        void refresh() {
            rows.clear();
            for(PlaneResult p:planes) if(p.classTable!=null) for(List<Object> row:p.classTable.rows()) rows.add(new ClassRow(p,((Number)row.get(0)).intValue()));
            fireTableDataChanged();
        }
        public int getRowCount(){return rows.size();}
        public int getColumnCount(){return 4;}
        public Class<?> getColumnClass(int col){return col<3?Integer.class:String.class;}
        public String getColumnName(int c){return new String[]{"Z","Time","Fibre ID","Class \u25be"}[c];}
        public Object getValueAt(int row,int col){ ClassRow r=rows.get(row);return col==0?r.plane.z:col==1?r.plane.t:col==2?r.id:new String[]{"Background","Dorsal","Ventral","Peripheral"}[r.plane.classes[r.id]]; }
        public boolean isCellEditable(int r,int c){return c==3;}
        public void setValueAt(Object value,int row,int col){
            ClassRow r=rows.get(row); int cls=Arrays.asList("Dorsal","Ventral","Peripheral").indexOf(value)+1;
            if(cls<1)return;editor.changeClass(r.plane,r.id,cls);
        }
    }
    private static final class ClassRow { final PlaneResult plane;final int id;ClassRow(PlaneResult p,int id){plane=p;this.id=id;} }
    private static void activate(ReviewSession s) {
        if(active==s && manager!=null && manager.isDisplayable()) return;
        boolean changed=active!=s;
        if(active!=null&&changed) { reconcile(); removeManaged(active);active.closeTables(); }
        active=s;
        if(managerClosed)manager=null;
        else{manager=RoiManager.getInstance();if(manager==null)manager=Boolean.getBoolean("filadh.layoutTest")?new RoiManager(true):new RoiManager();observeManager(manager);refreshManager();if(!Boolean.getBoolean("filadh.layoutTest")){org.filadh.fiji.FilAdhPlugin.largeFont(manager);manager.pack();manager.setVisible(true);}}
        if(changed){s.displayPlane();s.showTables();}
    }
    private static void removeManaged(ReviewSession s) {
        if(manager==null) return;
        updating=true;
        try {
            Roi[] all=manager.getRoisAsArray();
            for(int i=all.length-1;i>=0;i--) if(s.owns(all[i])) manager.delete(i);
        } finally {updating=false;}
    }
    private boolean owns(Roi r) {
        String id=r.getProperty("FilAdh.ID"); return id!=null && id.startsWith("FilAdh-"+key+"-");
    }
    private static void refreshManager() {
        if(active==null || manager==null)return;
        setDeleteEnabled(manager,active.allowDeletion);
        removeManaged(active); updating=true;
        try {
            for(PlaneResult p:active.planes) for(Roi r:p.rois.values()) manager.addRoi(AtomicFiles.copyRoi(r));
            manager.runCommand("Show None");active.sourceOverlay();active.restoreManagerSelection();lockSelection(active.source);
        } finally {updating=false;}
    }
    private static void tick() {
        try {
            ImagePlus current=WindowManager.getCurrentImage();
            synchronized(SESSIONS) { for(ReviewSession s:SESSIONS) if(s.matches(current) && active!=s) {activate(s);break;} }
            if(active==null)return;
            RoiManager existing=RoiManager.getInstance();
            if(existing==null || !existing.isDisplayable()) {if(manager!=null)managerWasClosed(manager);}
            else if(existing!=manager) {manager=existing;managerClosed=false;observeManager(manager);refreshManager();}
            reconcile();active.editor.followManager(manager); if(current==null)return; if(current==active.source) {
                lockSelection(current);
                active.displayPlane();
                Overlay overlay=current.getOverlay();
                if(overlay==null || overlay.isSelectable() || overlay.isDraggable()||active.overlayC!=current.getC()||active.overlayZ!=current.getZ()||active.overlayT!=current.getT())active.sourceOverlay();
            }
            if(active.matches(current))lockSelection(current);
            for(PlaneResult p:active.planes) if(current==p.classImage) {
                Overlay overlay=current.getOverlay();
                if(overlay==null || overlay.isSelectable() || overlay.isDraggable())p.rebuildClassImage();
            }
        } catch(Throwable e) {IJ.log("FilAdh review: "+e);}
    }
    private static void lockSelection(ImagePlus image) {
        Roi selected=image.getRoi();
        if(selected!=null && active!=null && active.owns(selected)) {
            updating=true;try{image.deleteRoi();}finally{updating=false;}
        }
    }
    private static void reconcile() {
        if(updating || active==null || manager==null||managerClosed)return;
        Set<String> present=new HashSet<String>();
        Roi[] entries=manager.getRoisAsArray();
        for(int i=0;i<entries.length;i++) if(active.owns(entries[i])) {
            String name=entries[i].getProperty("FilAdh.ID");present.add(name);
            // Native Update/drag/rename cannot change canonical segmentation geometry.
            for(PlaneResult p:active.planes) if(p.rois.containsKey(name)) {
                Roi canonical=p.rois.get(name);
                if(!sameGeometry(canonical,entries[i]) || !canonical.getName().equals(entries[i].getName())) manager.setRoi(AtomicFiles.copyRoi(canonical),i);
            }
        }
        Map<PlaneResult,List<String>> removed=new LinkedHashMap<PlaneResult,List<String>>();
        for(PlaneResult p:active.planes){List<String> names=new ArrayList<String>();for(String name:p.rois.keySet())if(!present.contains(name))names.add(name);if(!names.isEmpty())removed.put(p,names);}
        if(!active.allowDeletion){if(!removed.isEmpty())refreshManager();}
        else active.editor.remove(removed);
    }
    private static void setDeleteEnabled(Component component,boolean enabled){if(component instanceof java.awt.Button&&"Delete".equals(((java.awt.Button)component).getLabel()))component.setEnabled(enabled);if(component instanceof javax.swing.AbstractButton&&"Delete".equals(((javax.swing.AbstractButton)component).getText()))component.setEnabled(enabled);if(component instanceof Container)for(Component child:((Container)component).getComponents())setDeleteEnabled(child,enabled);}
    /** Test hook uses the same reconciliation as the visible native manager. */
    public static void synchronizeNow(){reconcile();}
    private boolean matches(ImagePlus image) {
        if(image==null)return false;if(image==source)return true;
        if(isResultViewer(image))return true;
        for(PlaneResult p:planes)if(image==p.faLabels || image==p.sfLabels || image==p.classImage)return true;
        return false;
    }
    private static boolean sameGeometry(Roi a,Roi b) {
        if(!a.getBounds().equals(b.getBounds()))return false;
        ij.process.FloatPolygon ap=a.getFloatPolygon(),bp=b.getFloatPolygon();
        if(ap.npoints!=bp.npoints)return false;
        for(int i=0;i<ap.npoints;i++)if(ap.xpoints[i]!=bp.xpoints[i] || ap.ypoints[i]!=bp.ypoints[i])return false;
        return true;
    }
}


