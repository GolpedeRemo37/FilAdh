package org.filadh.fiji;

import ij.*;
import ij.plugin.PlugIn;
import java.awt.*;
import java.awt.event.*;
import java.io.*;
import java.util.*;
import java.util.List;
import javax.swing.*;
import org.filadh.fiji.ui.*;
import org.filadh.fiji.v41.*;

/** Three explicit inputs, browsed independently until their saved files can be matched. */
public final class FilAdhClassifierPlugin implements PlugIn {
    private static FilAdhClassifierPlugin instance;
    private JFrame frame;
    private boolean closing;
    private final LogPanel log=new LogPanel();
    private final ImageSelectionPanel[] viewers=new ImageSelectionPanel[3];
    private final ImagePlus[] seenSources=new ImagePlus[3];
    private final List<File>[] files=new List[]{Collections.emptyList(),Collections.emptyList(),Collections.emptyList()};
    private final List<File>[] roots=new List[]{Collections.emptyList(),Collections.emptyList(),Collections.emptyList()};
    private final int[] indices=new int[3];
    private final String[] suffixes={"","",""};
    private final Set<ImagePlus> owned=Collections.newSetFromMap(new IdentityHashMap<ImagePlus,Boolean>());
    private List<ClassifierEngine.Pair> matched=Collections.emptyList();
    private String pairingError,outcome;
    private final JButton run=new JButton("Run"),pause=new JButton("Pause"),cancelButton=new JButton();
    private boolean stopping;
    private final JButton parametersButton=new JButton("Analysis settings..."),metricsButton=new JButton("CSV metrics...");
    private final JButton undoButton=new JButton(),redoButton=new JButton();
    private final JProgressBar progress=new JProgressBar(0,100);
    private final RunConfig options=new RunConfig();
    { options.allZ=false;options.allT=false;options.allSeries=false; }
    private ClassifierEngine engine;
    private boolean busy,loading,syncing;
    private boolean processCollection=true;
    private javax.swing.Timer timer;

    public void run(String arg) {
        ResultOverlayLock.install();
        SwingUtilities.invokeLater(()->{
            if(instance!=null&&instance.frame!=null&&instance.frame.isDisplayable()) {
                if(!Boolean.getBoolean("filadh.layoutTest"))instance.frame.toFront();
                return;
            }
            instance=this;show();
        });
    }
    private void closeWindow(){
        if(closing)return;closing=true;stopping=true;if(engine!=null)engine.stop();
        if(timer!=null)timer.stop();frame.dispose();if(instance==this)instance=null;finishClose();
    }
    private void finishClose(){
        if(!closing||busy||loading)return;
        for(ImageSelectionPanel viewer:viewers)viewer.dispose();Arrays.fill(seenSources,null);
        releaseUnused(true);
    }
    private void show() {
        frame=new JFrame("FilAdh Classifier");
        frame.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        frame.addWindowListener(new WindowAdapter(){public void windowClosing(WindowEvent e){closeWindow();}});
        JPanel content=new JPanel(new BorderLayout(8,3));
        content.setBorder(BorderFactory.createEmptyBorder(8,12,8,12));
        JPanel heading=new JPanel(new FlowLayout(FlowLayout.CENTER,14,0));
        JLabel title=new JLabel("FilAdh Classifier");title.setFont(title.getFont().deriveFont(Font.BOLD,30f));
        heading.add(title);heading.add(new JLabel("Classify actin filaments from existing masks."));content.add(heading,BorderLayout.NORTH);
        JPanel images=new ViewerRow();
        String[] names={"Actin image","Filament masks","Focal adhesion masks"};
        for(int i=0;i<3;i++) {
            final int role=i;
            ImageSelectionPanel viewer=new ImageSelectionPanel(names[i],log);viewers[i]=viewer;
            viewer.analysisSwitch().setVisible(false);viewer.setAllowResultInput(true);viewer.setActiveImageLabel("Active Image");viewer.setKeepChannelOnSeries(true);viewer.setMaskPreview(i>0);
            viewer.setOpenFilesListener(selected->open(role,selected));
            viewer.setOpenFileListener(file->open(role,Collections.singletonList(file)));
            viewer.setSingleImageListener(()->{files[role]=Collections.emptyList();roots[role]=Collections.emptyList();indices[role]=0;});
            viewer.setNavigationListener(direction->navigate(role,direction));
            viewer.setSelectionChangedListener(()->changed(role));images.add(viewer);
        }
        JScrollPane scroll=new JScrollPane(images,ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.getVerticalScrollBar().setUnitIncrement(28);content.add(scroll,BorderLayout.CENTER);
        JPanel footer=new JPanel();footer.setLayout(new BoxLayout(footer,BoxLayout.Y_AXIS));
        JPanel controls=new JPanel(new BorderLayout(8,0)),settings=new JPanel(new GridLayout(1,2,8,0));
        JPanel history=new JPanel(new FlowLayout(FlowLayout.RIGHT,5,0));
        settings.add(parametersButton);settings.add(metricsButton);controls.add(settings,BorderLayout.CENTER);
        undoButton.setIcon(new FilAdhPlugin.HistoryIcon(false));redoButton.setIcon(new FilAdhPlugin.HistoryIcon(true));
        for(JButton button:new JButton[]{undoButton,redoButton}){button.setPreferredSize(new Dimension(48,34));button.setMargin(new Insets(2,5,2,5));history.add(button);}
        controls.add(history,BorderLayout.EAST);footer.add(controls);
        undoButton.getAccessibleContext().setAccessibleName("Undo class change");redoButton.getAccessibleContext().setAccessibleName("Redo class change");
        undoButton.setToolTipText("Undo class change - Ctrl+Z");redoButton.setToolTipText("Redo class change - Ctrl+Y");
        undoButton.addActionListener(e->ReviewSession.undoCurrent());redoButton.addActionListener(e->ReviewSession.redoCurrent());
        parametersButton.addActionListener(e->parameters());
        metricsButton.addActionListener(e->{List<String> selected=MeasurementSelectionDialog.show(frame,options.settings.selectedMeasurementColumns);if(selected!=null&&!selected.isEmpty())options.settings.selectedMeasurementColumns=selected;});
        run.setIcon(new FilAdhPlugin.ControlIcon(0));pause.setIcon(new FilAdhPlugin.ControlIcon(1));
        cancelButton.setIcon(new FilAdhPlugin.ControlIcon(2));cancelButton.getAccessibleContext().setAccessibleName("Stop processing");
        JPanel actions=UiLayout.actionRow(run,pause,cancelButton,progress);actions.setMaximumSize(new Dimension(Integer.MAX_VALUE,34));footer.add(actions);
        progress.setUI(new javax.swing.plaf.basic.BasicProgressBarUI());progress.setForeground(new Color(25,125,190));progress.setBackground(new Color(225,237,246));
        progress.setStringPainted(true);progress.setPreferredSize(new Dimension(800,30));
        log.setPreferredSize(new Dimension(800,72));footer.add(log);content.add(footer,BorderLayout.SOUTH);
        run.addActionListener(e->start());
        pause.addActionListener(e->{if(engine!=null)engine.pause();update();});
        cancelButton.addActionListener(e->{if(!busy)return;stopping=true;engine.stop();progress.setString("Stopping - discarding incomplete plane...");update();});
        frame.setContentPane(content);FilAdhPlugin.largeFont(frame);
        Rectangle screen=GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        frame.setSize(Math.min(1400,screen.width-30),Math.min(1100,screen.height-30));frame.setMinimumSize(new Dimension(900,760));
        bind(KeyEvent.VK_Z,"undo",()->ReviewSession.undoCurrent());bind(KeyEvent.VK_Y,"redo",()->ReviewSession.redoCurrent());
        timer=new javax.swing.Timer(350,e->update());timer.start();update();
        log.appendLine("Load an actin image and both masks, or drop a FilAdh experiment folder to fill all three viewers. Arrows browse matched images.");
        if(!Boolean.getBoolean("filadh.layoutTest"))frame.setVisible(true);
    }
    private void bind(int key,String name,Runnable action) {
        JRootPane root=frame.getRootPane();
        if(key==KeyEvent.VK_Y)root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(KeyEvent.VK_Z,InputEvent.CTRL_DOWN_MASK|InputEvent.SHIFT_DOWN_MASK),name);
        root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(key,InputEvent.CTRL_DOWN_MASK),name);
        root.getActionMap().put(name,new AbstractAction(){public void actionPerformed(ActionEvent e){if(!(KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner() instanceof javax.swing.text.JTextComponent))action.run();}});
    }
    private File currentFile(int role){return indices[role]<0||indices[role]>=files[role].size()?null:files[role].get(indices[role]);}
    private boolean sameSource(int a,int b){ImagePlus x=viewers[a].getImage(),y=viewers[b].getImage();if(x==null||y==null)return false;if(x==y)return true;File p=currentFile(a),q=currentFile(b);if(p==null||q==null)return false;try{return p.getCanonicalFile().equals(q.getCanonicalFile());}catch(IOException e){return false;}}
    private void ensureDistinctForRole(int role){ensureDistinctForRole(role,new boolean[3]);}
    private void ensureDistinctForRole(int role,boolean[] pending){ImagePlus image=viewers[role].getImage();if(image==null)return;Set<Integer> used=new HashSet<Integer>();for(int i=0;i<3;i++)if(i!=role&&!pending[i]&&sameSource(role,i)&&viewers[i].assignedChannel()>0)used.add(viewers[i].assignedChannel());if(!used.contains(viewers[role].assignedChannel()))return;for(int channel=1;channel<=image.getNChannels();channel++)if(!used.contains(channel)){viewers[role].setChannel(channel);return;}}
    private boolean channelConflict(){for(int a=0;a<3;a++)for(int b=a+1;b<3;b++)if(sameSource(a,b)&&viewers[a].assignedChannel()>0&&viewers[a].assignedChannel()==viewers[b].assignedChannel())return true;return false;}
    private boolean hasCollections(){for(List<File> list:files)if(list.size()>1)return true;return false;}
    private boolean allSaved(){for(List<File> list:files)if(list.isEmpty())return false;return true;}
    private File singleFolder(int role){return roots[role].size()==1&&roots[role].get(0).isDirectory()?roots[role].get(0):null;}

    private void open(int role,List<File> selected) {
        if(busy||loading||BatchEngine.isRunning())return;
        try {
            List<OutputBundle.Entry> experiment=OutputBundle.discover(selected);
            if(!experiment.isEmpty()){openExperiment(role,selected,experiment);return;}
            List<File> expanded=ClassifierSources.expand(selected);
            if(role==1){List<File> labels=ClassifierSources.filamentMasks(expanded);if(!labels.equals(expanded))log.appendLine("SF_classes.tif stores class colours. Loaded the linked SF_labels.tif object masks instead.");expanded=labels;}
            int[] target=indices.clone();target[role]=0;
            List<File> oldFiles=files[role],oldRoots=roots[role];
            files[role]=expanded;roots[role]=new ArrayList<File>(selected);
            load(new int[]{role},target,false,()->{
                files[role]=oldFiles;roots[role]=oldRoots;
            });
        } catch(Exception e){message(e.getMessage());}
    }
    private void openExperiment(int requestedRole,List<File> selected,List<OutputBundle.Entry> entries){
        boolean complete=true;for(OutputBundle.Entry entry:entries)complete&=entry.complete();
        int[] roles=complete?new int[]{0,1,2}:new int[]{requestedRole};
        for(OutputBundle.Entry entry:entries)for(int role:roles)if(entry.files[role]==null)throw new IllegalArgumentException("This result has no "+(role==1?"filament masks":role==2?"adhesion masks":"actin image")+": "+entry.folder);
        List<File>[] oldFiles=files.clone(),oldRoots=roots.clone();String[] oldSuffix=suffixes.clone();int[] target=indices.clone();
        for(int role:roles){List<File> list=new ArrayList<File>();for(OutputBundle.Entry entry:entries)list.add(entry.files[role]);files[role]=list;roots[role]=new ArrayList<File>(selected);suffixes[role]="";target[role]=0;}
        load(roles,target,false,()->{for(int role:roles){files[role]=oldFiles[role];roots[role]=oldRoots[role];suffixes[role]=oldSuffix[role];}},()->{
            OutputBundle.suggest(entries.get(0),options);options.seriesFrom=options.seriesTo=0;options.seriesStep=1;options.allSeries=true;int[] z=options.zBounds(viewers[requestedRole].getImage().getNSlices()),t=options.tBounds(viewers[requestedRole].getImage().getNFrames());
            syncing=true;try{for(ImageSelectionPanel viewer:viewers)viewer.setPlane(z[0],t[0]);}finally{syncing=false;}
            log.appendLine("Loaded "+entries.size()+" saved image set(s). Masks are linked to their source images; Analysis settings starts with the saved Z/time range.");
        });
    }
    /** Load all affected viewers before committing any of them. Failed imports keep the previous previews. */
    private void load(int[] roles,int[] target,boolean keepChannels,Runnable rollback) {load(roles,target,keepChannels,rollback,null);}
    private void load(int[] roles,int[] target,boolean keepChannels,Runnable rollback,Runnable afterLoad) {
        loading=true;pairingError=null;outcome=null;progress.setIndeterminate(true);progress.setString("Opening images...");update();
        File[] selected=new File[3];int[] channels=new int[3];
        for(int role:roles){selected[role]=files[role].get(target[role]);channels[role]=keepChannels?viewers[role].assignedChannel():0;}
        new SwingWorker<Map<File,ImagePlus[]>,Void>() {
            protected Map<File,ImagePlus[]> doInBackground()throws Exception {
                Map<File,ImagePlus[]> result=new LinkedHashMap<File,ImagePlus[]>();
                try {
                    for(int role:roles)if(!result.containsKey(selected[role])){
                        ImagePlus[] opened=BatchEngine.browse(selected[role]);
                        for(ImagePlus image:opened)image.setProperty("FilAdh.SourcePath",selected[role].getAbsolutePath());
                        result.put(selected[role],opened);
                    }
                    return result;
                } catch(Exception e){for(ImagePlus[] list:result.values())for(ImagePlus image:list)image.close();throw e;}
            }
            protected void done() {
                boolean success=false;
                try {
                    Map<File,ImagePlus[]> opened=get();if(closing){for(ImagePlus[] batch:opened.values())for(ImagePlus image:batch){image.changes=false;image.close();image.flush();}return;}syncing=true;
                    try {
                        for(int role:roles){ImagePlus[] images=opened.get(selected[role]);Collections.addAll(owned,images);viewers[role].setSeriesImages(images);indices[role]=target[role];if(channels[role]>0&&channels[role]<=viewers[role].getImage().getNChannels())viewers[role].setChannel(channels[role]);}
                        if(!keepChannels){boolean[] pending=new boolean[3];for(int role:roles)pending[role]=true;for(int role:roles){pending[role]=false;ensureDistinctForRole(role,pending);}}for(int role=0;role<3;role++)seenSources[role]=viewers[role].getImage();
                        ImageSelectionPanel anchor=viewers[0].getImage()!=null?viewers[0]:viewers[roles[0]];int z=anchor.selectedSlice(),t=anchor.selectedFrame();for(ImageSelectionPanel viewer:viewers)viewer.setPlane(z,t);
                    } finally{syncing=false;}
                    if(afterLoad!=null)afterLoad.run();
                    success=true;log.appendLine("Showing "+selected[roles[0]].getName());
                } catch(Exception e){if(rollback!=null)rollback.run();Throwable cause=e.getCause()==null?e:e.getCause();message("Could not open this selection: "+cause.getMessage());}
                finally{loading=false;progress.setIndeterminate(false);if(closing)finishClose();else{releaseUnused(false);refreshPairs(success);update();}}
            }
        }.execute();
    }
    private void releaseUnused(boolean closing) {
        Set<ImagePlus> used=Collections.newSetFromMap(new IdentityHashMap<ImagePlus,Boolean>());
        if(!closing)for(ImageSelectionPanel viewer:viewers)Collections.addAll(used,viewer.seriesImages());
        for(Iterator<ImagePlus> it=owned.iterator();it.hasNext();) {
            ImagePlus image=it.next();if(!used.contains(image)){if(!ReviewSession.isReviewed(image)){image.changes=false;image.close();image.flush();}it.remove();}
        }
    }
    private int pairIndex(){File file=currentFile(0);for(int i=0;i<matched.size();i++)if(matched.get(i).files[0].equals(file))return i;return -1;}
    private void refreshPairs(boolean align) {
        matched=Collections.emptyList();pairingError=null;
        if(allSaved()) {
            try {matched=ClassifierEngine.pairs(inputs());}
            catch(IllegalArgumentException e){pairingError=e.getMessage();log.appendLine(pairingError);}
        } else if(hasCollections()) pairingError="Open saved images or folders in all three viewers to match a collection.";
        if(align&&!loading&&!matched.isEmpty()) {
            int index=pairIndex();if(index<0)index=0;
            ClassifierEngine.Pair pair=matched.get(index);int[] target=indices.clone();boolean different=false;
            for(int role=0;role<3;role++){target[role]=files[role].indexOf(pair.files[role]);different|=target[role]!=indices[role];}
            if(different)load(new int[]{0,1,2},target,true,null);
        }
    }
    private void navigate(int role,int direction) {
        if(busy||loading||BatchEngine.isRunning())return;
        if(!matched.isEmpty()) {
            int next=pairIndex()+direction;if(next<0||next>=matched.size())return;
            int[] target=indices.clone();for(int i=0;i<3;i++)target[i]=files[i].indexOf(matched.get(next).files[i]);
            load(new int[]{0,1,2},target,true,null);
        } else {
            int next=indices[role]+direction;if(next<0||next>=files[role].size())return;
            int[] target=indices.clone();target[role]=next;load(new int[]{role},target,true,null);
        }
    }
    private void changed(int role) {
        if(syncing||loading)return;outcome=null;syncing=true;
        try {ImageSelectionPanel origin=viewers[role];ImagePlus image=origin.getImage();if(seenSources[role]!=image)ensureDistinctForRole(role);int position=origin.selectedSeries();for(int i=0;i<3;i++)if(i!=role){if(origin.seriesCount()>1&&position<=viewers[i].seriesCount()&&viewers[i].selectedSeries()!=position)viewers[i].setSeriesPosition(position);int z=image!=null&&image.getNSlices()>1?origin.selectedSlice():viewers[i].selectedSlice();int t=image!=null&&image.getNFrames()>1?origin.selectedFrame():viewers[i].selectedFrame();viewers[i].setPlane(z,t);}for(int i=0;i<3;i++)seenSources[i]=viewers[i].getImage();}
        finally{syncing=false;}
        releaseUnused(false);refreshPairs(false);update();
    }
    private void update() {
        if(viewers[0]==null)return;
        boolean locked=busy||loading||BatchEngine.isRunning(),ready=true;
        for(int i=0;i<3;i++) {
            ImageSelectionPanel viewer=viewers[i];ready&=viewer.getImage()!=null&&viewer.assignedChannel()>0;
            viewer.setControlsEnabled(!locked);
            if(!loading){File file=currentFile(i);viewer.setInputFolder(file==null?null:file.getParentFile());
                int count=matched.isEmpty()?files[i].size():matched.size(),index=matched.isEmpty()?indices[i]:Math.max(0,pairIndex());
                viewer.setCollectionPosition(index,count,index>0,index+1<count);}
        }
        String activePairError=pairingError;
        if(!processCollection){activePairError=null;if(!loading&&allSaved())try{ClassifierEngine.pairs(runInputs());}catch(IllegalArgumentException e){activePairError=e.getMessage();}}
        boolean conflict=!loading&&channelConflict();ready&=activePairError==null&&!conflict;
        run.setToolTipText((processCollection?"Process all matched inputs":"Process the displayed matched inputs")+" using the Z/time/position choices in Analysis settings.");
        parametersButton.setEnabled(!locked);metricsButton.setEnabled(!locked);
        undoButton.setEnabled(!locked&&ReviewSession.canUndoCurrent());redoButton.setEnabled(!locked&&ReviewSession.canRedoCurrent());
        boolean paused=busy&&engine!=null&&engine.isPaused();run.setText(paused?"Resume":"Run");run.setEnabled(!stopping&&(paused||(!locked&&ready&&rangeError()==null)));
        pause.setText("");pause.setIcon(new FilAdhPlugin.ControlIcon(1));pause.setToolTipText("Pause after the current stage; use Run to resume");pause.getAccessibleContext().setAccessibleName("Pause processing");pause.setEnabled(busy&&!paused&&!stopping);cancelButton.setToolTipText("Stop now: cancel active inference and discard the incomplete plane");cancelButton.setEnabled(busy&&!stopping);
        if(!busy&&!loading){progress.setString(BatchEngine.isRunning()?"Another analysis is running":outcome!=null?outcome:activePairError!=null?"Check file pairs in Analysis settings":rangeError()!=null?rangeError():conflict?"Choose different channels for the shared image":ready?"Ready":"Open three inputs and choose their channels");progress.setToolTipText(activePairError);}
    }
    private String rangeError(){ImagePlus image=viewers[0].getImage();if(image==null)return null;try{options.zBounds(image.getNSlices());options.tBounds(image.getNFrames());options.seriesBounds(viewers[0].seriesCount());return null;}catch(IllegalArgumentException e){return "Range exceeds input - review Analysis settings";}}
    private File defaultOutput() {
        if(options.output!=null)return options.output;
        File raw=files[0].isEmpty()?null:files[0].get(0);if(raw!=null)return new File(raw.getParentFile(),"FilAdh-results");
        ImagePlus image=viewers[0].getImage();if(image!=null&&image.getOriginalFileInfo()!=null&&image.getOriginalFileInfo().directory!=null)return new File(image.getOriginalFileInfo().directory,"FilAdh-results");
        return null;
    }
    private ClassifierEngine.Input[] inputs() {
        ClassifierEngine.Input[] result=new ClassifierEngine.Input[3];boolean saved=allSaved();
        for(int i=0;i<3;i++){
            result[i]=new ClassifierEngine.Input(viewers[i].seriesImages(),saved?singleFolder(i):null,viewers[i].assignedChannel(),suffixes[i]);
            if(saved)result[i].files=files[i].toArray(new File[0]);
        }
        return result;
    }
    private ClassifierEngine.Input[] runInputs(){
        ClassifierEngine.Input[] selected=inputs();
        if(processCollection||!allSaved())return selected;
        for(int i=0;i<3;i++){selected[i].folder=null;selected[i].files=new File[]{currentFile(i)};}
        return selected;
    }
    private RunConfig snapshot() {
        RunConfig c=options.forInput(null,null,1);c.output=defaultOutput();c.z=viewers[0].selectedSlice();c.t=viewers[0].selectedFrame();c.series=viewers[0].selectedSeries();return c;
    }
    private void start() {
        if(busy){if(engine.isPaused())engine.resume();update();return;}
        RunConfig config=snapshot();
        if(config.output==null){String dir=new ij.io.DirectoryChooser("Save classifier results").getDirectory();if(dir==null)return;options.output=RunConfig.path(dir);config.output=options.output;}
        ClassifierEngine.Input[] selected=runInputs();
        engine=new ClassifierEngine((d,n,s)->SwingUtilities.invokeLater(()->{progress.setIndeterminate(false);progress.setValue((int)(100.0*d/Math.max(1,n)));if(!stopping)progress.setString(s);}),log::appendLine,this::confirmMissingCoverage);
        busy=true;stopping=false;outcome=null;progress.setValue(0);progress.setIndeterminate(true);update();
        new SwingWorker<File,Void>() {
            protected File doInBackground()throws Exception{return engine.run(selected,config);}
            protected void done(){busy=false;if(closing){try{get();}catch(Exception e){log.appendLine("Closed: "+e);}engine=null;finishClose();return;}engine=null;boolean stopped=stopping;stopping=false;progress.setIndeterminate(false);try{File result=get();if(result!=null){log.appendLine("Results saved in "+result.getAbsolutePath());outcome=stopped?"Stopped - adjust settings and Run again":progress.getString();}else outcome=stopped?"Stopped - adjust settings and Run again":"Cancelled - no results written";}catch(Exception e){Throwable cause=e.getCause()==null?e:e.getCause();outcome="Could not classify - see Log";message(cause.getMessage());}update();}
        }.execute();
    }
    private boolean confirmMissingCoverage(List<OutputBundle.MissingPlane> planes) throws Exception {
        final boolean[] accepted={false};
        Runnable prompt=()->{
            Object[] choices={"Continue", "Cancel"};
            accepted[0]=JOptionPane.showOptionDialog(frame,missingCoveragePanel(planes),"Missing segmentation",JOptionPane.DEFAULT_OPTION,JOptionPane.WARNING_MESSAGE,null,choices,choices[1])==0;
        };
        if(SwingUtilities.isEventDispatchThread())prompt.run();else SwingUtilities.invokeAndWait(prompt);
        return accepted[0];
    }
    public static JPanel missingCoveragePanel(List<OutputBundle.MissingPlane> planes) {
        JTextArea details=new JTextArea();details.setEditable(false);details.setFont(details.getFont().deriveFont(15f));
        StringBuilder text=new StringBuilder();for(OutputBundle.MissingPlane p:planes)text.append(p.description()).append('\n');details.setText(text.toString());details.setCaretPosition(0);
        JScrollPane scroll=new JScrollPane(details);scroll.setPreferredSize(new Dimension(720,Math.min(260,Math.max(80,planes.size()*25+15))));
        JPanel panel=new JPanel(new BorderLayout(0,10));
        JLabel explanation=new JLabel("<html>Some selected planes have no saved segmentation.<br>Continue to save a black classification image for each listed plane (no classification measurements).<br>Available masks remain available. Check the affected images and coordinates below.</html>");
        explanation.setFont(explanation.getFont().deriveFont(16f));panel.add(explanation,BorderLayout.NORTH);panel.add(scroll,BorderLayout.CENTER);return panel;
    }
    private void message(String text){log.appendLine(text);if(!Boolean.getBoolean("filadh.layoutTest"))IJ.showMessage("FilAdh Classifier",text);}
    private void parameters() {
        RunConfig current=snapshot();ImagePlus raw=viewers[0].getImage();File file=currentFile(0);
        String key=RunConfig.pixelKey(file,raw,viewers[0].selectedSeries());
        ParametersPanel panel=new ParametersPanel(options.settings,options.rescale,options.targetPixel,options.allZ,options.allT,options.allSeries,raw,viewers[0].selectedSeries(),options.pixelOverrides.get(key),current,viewers[0].seriesCount(),current.output);
        panel.setShowReview(options.review);panel.forClassifier();panel.setFileSelection(processCollection,Math.max(1,matched.size()));JPanel body=new JPanel(new BorderLayout());body.add(panel,BorderLayout.CENTER);
        JPanel pairing=new JPanel(new GridLayout(0,2,6,5));JTextField[] suffix=new JTextField[3];
        pairing.setBorder(BorderFactory.createTitledBorder("Filename endings - optional for collections that do not match automatically"));
        String[] labels={"Actin filename ending","Filament mask filename ending","Adhesion mask filename ending"};
        for(int i=0;i<3;i++){pairing.add(new JLabel(labels[i]));suffix[i]=new JTextField(suffixes[i],12);pairing.add(suffix[i]);suffix[i].setToolTipText("Example: _actin, _SF or _FA. Do not include the file extension.");}
        body.add(pairing,BorderLayout.NORTH);FilAdhPlugin.largeFont(body);JScrollPane scroll=new JScrollPane(body);UiLayout.styleScrollPane(scroll);
        Rectangle screen=GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();scroll.setPreferredSize(new Dimension(Math.min(1050,screen.width-100),Math.min(720,screen.height-160)));
        while(JOptionPane.showConfirmDialog(frame,scroll,"Classifier analysis settings",JOptionPane.OK_CANCEL_OPTION,JOptionPane.PLAIN_MESSAGE)==JOptionPane.OK_OPTION) {
            try {
                panel.validateValues();processCollection=panel.processCollection();options.settings=panel.settings();options.output=panel.outputFolder();options.rescale=panel.rescale();options.targetPixel=panel.target();options.review=panel.showReview();
                options.allZ=panel.allZ();options.allT=panel.allT();options.allSeries=panel.allSeries();panel.copyRangesTo(options);
                double[] pixels=panel.pixelSize();if(pixels==null)options.pixelOverrides.remove(key);else options.pixelOverrides.put(key,pixels);
                for(int i=0;i<3;i++)suffixes[i]=suffix[i].getText().trim();refreshPairs(true);update();break;
            } catch(Exception e){message(e.getMessage());}
        }
    }
    private final class ViewerRow extends JPanel implements Scrollable {
        ViewerRow(){super(new GridLayout(1,3,8,0));}
        public Dimension getMinimumSize(){int height=250;for(ImageSelectionPanel viewer:viewers)if(viewer!=null)height=Math.max(height,viewer.minimumViewerHeight());return new Dimension(1,height);}
        public Dimension getPreferredSize(){return new Dimension(getParent() instanceof JViewport?getParent().getWidth():1200,getMinimumSize().height);}
        public Dimension getPreferredScrollableViewportSize(){return getPreferredSize();}
        public int getScrollableUnitIncrement(Rectangle r,int o,int d){return 28;}
        public int getScrollableBlockIncrement(Rectangle r,int o,int d){return Math.max(28,r.height-40);}
        public boolean getScrollableTracksViewportWidth(){return true;}
        public boolean getScrollableTracksViewportHeight(){return getParent() instanceof JViewport&&getParent().getHeight()>=getMinimumSize().height;}
    }
}
