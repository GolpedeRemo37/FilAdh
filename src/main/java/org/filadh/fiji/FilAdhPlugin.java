package org.filadh.fiji;

import ij.*;
import ij.gui.GenericDialog;
import ij.io.*;
import ij.plugin.PlugIn;
import ij.plugin.frame.Recorder;
import org.filadh.fiji.v41.*;
import org.filadh.fiji.domain.PipelineSettings;
import org.filadh.fiji.results.MeasurementColumns;
import org.filadh.fiji.ui.ImageSelectionPanel;
import org.filadh.fiji.ui.AnalysisSwitch;
import org.filadh.fiji.ui.LogPanel;
import org.filadh.fiji.ui.MeasurementSelectionDialog;
import org.filadh.fiji.ui.ParametersPanel;
import org.filadh.fiji.ui.UiLayout;
import java.awt.*;
import java.awt.event.*;
import java.io.File;
import java.util.*;
import java.util.List;
import javax.swing.*;

/** Compact Fiji front end with embedded image viewers and native Fiji analysis tools. */
public final class FilAdhPlugin implements PlugIn {
    private static FilAdhPlugin instance;
    private JFrame frame;
    private boolean closing;
    private JComboBox<ImageChoice> images;
    private File inputFolder,outputFolder;
    private List<File> collectionFiles=Collections.emptyList();
    private int collectionIndex;
    private final List<File>[] roleFiles=new List[]{Collections.emptyList(),Collections.emptyList()};
    private final int[] roleIndex=new int[2];
    private boolean sharedInputs=true;
    private List<SegmentationSources.Pair> matchedInputs=Collections.emptyList();
    private String pairingError;
    private BatchEngine activeEngine;
    private final JButton cancelButton=new JButton();
    private boolean processCollection=true;
    private final Set<ImagePlus> owned=Collections.newSetFromMap(new IdentityHashMap<ImagePlus,Boolean>());
    private final JComboBox<String> fa=new JComboBox<String>(),sf=new JComboBox<String>();
    private final JButton run=new JButton("Run"),stop=new JButton("Stop");
    private final JProgressBar progress=new JProgressBar(0,100);
    private final JLabel status=new JLabel("Open an image or choose a folder to begin.");
    private final JLabel dimensions=new JLabel("C: -   Z: -   T: -");
    private final JLabel scaleNote=new JLabel("Finer images are downscaled to 0.108 um/pixel; labels return to original size.");
    private PipelineSettings settings=new RunConfig().settings;
    private boolean rescale=true;
    private boolean reviewResults=true;
    private double targetPixel=.108;
    private final Map<String,double[]> pixelOverrides=new LinkedHashMap<String,double[]>();
    private volatile boolean busy,loading,stopping;
    private javax.swing.Timer refresh;
    private ImageSelectionPanel faViewer,sfViewer;
    private JPanel viewers;
    private boolean syncing;
    private AnalysisSwitch enableFa,enableSf;
    private final LogPanel log=new LogPanel();
    private final JCheckBox zStack=new JCheckBox("Z stack"),timeSeries=new JCheckBox("Time series"),filePositions=new JCheckBox("File positions");
    private final JButton parametersButton=new JButton("Analysis settings..."),metricsButton=new JButton("CSV metrics...");
    private int rememberedFa=1,rememberedSf=1;
    private final JButton undoButton=new JButton("Undo"),redoButton=new JButton("Redo");
    private final RunConfig scopeSettings=new RunConfig();

    public void run(String argument) {
        ResultOverlayLock.install();
        String options=Macro.getOptions();
        if("stop".equals(argument)) {BatchEngine.stopCurrent();return;}
        if((options!=null && !options.trim().isEmpty()) || (argument!=null && argument.contains("output="))) {
            RunConfig c=RunConfig.fromOptions(options==null?argument:options);
            if(c.input==null&&c.files==null){c.image=WindowManager.getCurrentImage();if(c.image!=null){c.z=c.image.getZ();c.t=c.image.getT();}}
            new BatchEngine(null).run(c);return;
        }
        SwingUtilities.invokeLater(()->{
            if(instance!=null && instance.frame!=null && instance.frame.isDisplayable()){instance.frame.toFront();return;}
            instance=this;show();
        });
    }
    public static void main(String[] args) {
        ImageJ app=new ImageJ();
        if(Menus.getCommands()!=null){Menus.getCommands().put("FilAdh","org.filadh.fiji.FilAdhPlugin");Menus.getCommands().put("FilAdh Classifier","org.filadh.fiji.FilAdhClassifierPlugin");}
        // A standalone launch can discover the older installed JAR's menu metadata.
        if(Menus.getCommands()!=null&&String.valueOf(Menus.getCommands().get("FilAdh Stop")).contains("org.filadh.fiji.FilAdhStop")){Menus.getCommands().remove("FilAdh Stop");removeLegacyStop(app.getMenuBar());}
        new FilAdhPlugin().run("");
    }
    private static void removeLegacyStop(MenuContainer parent){if(parent instanceof MenuBar){MenuBar bar=(MenuBar)parent;for(int i=0;i<bar.getMenuCount();i++)removeLegacyStop(bar.getMenu(i));}else if(parent instanceof Menu){Menu menu=(Menu)parent;for(int i=menu.getItemCount()-1;i>=0;i--){MenuItem item=menu.getItem(i);if(item instanceof Menu)removeLegacyStop((Menu)item);else if("FilAdh Stop".equals(item.getLabel()))menu.remove(i);}}}
    private void closeWindow(){
        if(closing)return;closing=true;stopping=true;if(activeEngine!=null)activeEngine.requestStop();
        if(refresh!=null)refresh.stop();frame.dispose();if(instance==this)instance=null;finishClose();
    }
    private void finishClose(){
        if(!closing||busy||loading)return;
        faViewer.dispose();sfViewer.dispose();
        releaseUnused(true);
    }
    private void show() {
        frame=new JFrame("FilAdh");
        frame.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        frame.addWindowListener(new WindowAdapter(){public void windowClosing(WindowEvent e){closeWindow();}});
        JPanel root=new WidthPanel();root.setBorder(BorderFactory.createEmptyBorder(8,12,0,12));
        GridBagConstraints g=new GridBagConstraints();g.gridx=0;g.gridy=0;g.weightx=1;g.fill=GridBagConstraints.HORIZONTAL;g.insets=new Insets(0,0,8,0);
        JPanel heading=new JPanel(new FlowLayout(FlowLayout.CENTER,14,0));
        JLabel title=new JLabel("FilAdh",SwingConstants.CENTER);title.setFont(title.getFont().deriveFont(Font.BOLD,34f));heading.add(title);
        JLabel tagline=new JLabel("Find adhesions. Trace & classify actin.",SwingConstants.CENTER);tagline.setFont(tagline.getFont().deriveFont(18f));heading.add(tagline);root.add(heading,g);
        images=new JComboBox<ImageChoice>();
        faViewer=new ImageSelectionPanel("Focal adhesions",log);sfViewer=new ImageSelectionPanel("Actin filaments",log);
        enableFa=faViewer.analysisSwitch();enableSf=sfViewer.analysisSwitch();
        faViewer.setSingleImageListener(()->clearRole(0));sfViewer.setSingleImageListener(()->clearRole(1));
        faViewer.setKeepChannelOnSeries(true);sfViewer.setKeepChannelOnSeries(true);
        faViewer.setNavigationListener(d->navigateRole(0,d));sfViewer.setNavigationListener(d->navigateRole(1,d));
        viewers=new JPanel(new GridLayout(1,2,10,0));viewers.add(faViewer);viewers.add(sfViewer);viewers.setPreferredSize(new Dimension(950,650));g.gridy++;g.weighty=1;g.fill=GridBagConstraints.BOTH;g.insets=new Insets(0,0,0,0);root.add(viewers,g);
        faViewer.setSelectionChangedListener(()->viewerChanged(faViewer,sfViewer,fa));sfViewer.setSelectionChangedListener(()->viewerChanged(sfViewer,faViewer,sf));
        faViewer.setOpenFileListener(f->openRole(0,Collections.singletonList(f)));sfViewer.setOpenFileListener(f->openRole(1,Collections.singletonList(f)));
        faViewer.setOpenFilesListener(f->openRole(0,f));sfViewer.setOpenFilesListener(f->openRole(1,f));
        faViewer.setShareInputListener(()->shareInput(0));sfViewer.setShareInputListener(()->shareInput(1));
        for(int i=0;i<=32;i++){fa.addItem(i==0?"Off":"Channel "+i);sf.addItem(i==0?"Off":"Channel "+i);}fa.setSelectedIndex(1);sf.setSelectedIndex(1);
        zStack.setToolTipText("Include every Z plane; otherwise use the Z selected in the viewer.");timeSeries.setToolTipText("Include every time frame; otherwise use the T selected in the viewer.");filePositions.setToolTipText("Include every field/position stored in each file; otherwise use the S selected in the viewer.");
        scaleNote.setText("Finer images are matched to training scale; outputs keep original dimensions.");
        JPanel settingsRow=new JPanel(new BorderLayout(10,0));JPanel settingsButtons=new JPanel(new GridLayout(1,2,10,0));settingsButtons.add(parametersButton);settingsButtons.add(metricsButton);settingsRow.add(settingsButtons,BorderLayout.CENTER);
        JPanel historyButtons=new JPanel(new FlowLayout(FlowLayout.RIGHT,5,0));undoButton.setText("");redoButton.setText("");undoButton.setIcon(new HistoryIcon(false));redoButton.setIcon(new HistoryIcon(true));
        for(JButton button:new JButton[]{undoButton,redoButton}){button.setPreferredSize(new Dimension(48,34));button.setMargin(new Insets(2,5,2,5));historyButtons.add(button);}settingsRow.add(historyButtons,BorderLayout.EAST);
        undoButton.getAccessibleContext().setAccessibleName("Undo correction");redoButton.getAccessibleContext().setAccessibleName("Redo correction");
        parametersButton.addActionListener(e->parameters());metricsButton.addActionListener(e->columns());undoButton.addActionListener(e->{ReviewSession.undoCurrent();updateState();});redoButton.addActionListener(e->{ReviewSession.redoCurrent();updateState();});
        undoButton.setToolTipText("Undo correction - Ctrl+Z");redoButton.setToolTipText("Redo correction - Ctrl+Y (also Ctrl+Shift+Z)");
        run.setIcon(new ControlIcon(0));stop.setIcon(new ControlIcon(1));run.setText("Run");stop.setText("Pause");
        cancelButton.setIcon(new ControlIcon(2));cancelButton.getAccessibleContext().setAccessibleName("Stop processing");
        JPanel actions=UiLayout.actionRow(run,stop,cancelButton,progress);
        progress.setStringPainted(true);progress.setString("Ready");progress.setPreferredSize(new Dimension(600,26));status.setPreferredSize(new Dimension(600,30));
        progress.setUI(new javax.swing.plaf.basic.BasicProgressBarUI());progress.setForeground(new Color(25,125,190));progress.setBackground(new Color(225,237,246));progress.setBorder(BorderFactory.createLineBorder(new Color(90,130,160)));progress.setString("Ready - 0%");
        JPanel footer=new JPanel();footer.setLayout(new BoxLayout(footer,BoxLayout.Y_AXIS));footer.setBorder(BorderFactory.createEmptyBorder(3,12,6,12));
        for(JComponent row:new JComponent[]{settingsRow,actions}){row.setAlignmentX(Component.LEFT_ALIGNMENT);row.setMaximumSize(new Dimension(Integer.MAX_VALUE,34));footer.add(row);footer.add(Box.createVerticalStrut(3));}
        log.setAlignmentX(Component.LEFT_ALIGNMENT);log.setPreferredSize(new Dimension(600,72));log.setMaximumSize(new Dimension(Integer.MAX_VALUE,72));footer.add(log);
        JPanel complete=new JPanel(new BorderLayout());complete.add(new JScrollPane(root,ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER),BorderLayout.CENTER);complete.add(footer,BorderLayout.SOUTH);
        frame.setContentPane(complete);frame.setJMenuBar(menu());largeFont(frame);
        Rectangle screen=GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();frame.setSize(Math.min(1180,screen.width-40),Math.min(1120,screen.height-40));frame.setMinimumSize(new Dimension(720,760));frame.setLocationByPlatform(true);
        enableFa.addActionListener(e->{if(enableFa.isSelected())fa.setSelectedIndex(rememberedFa);else{rememberedFa=Math.max(1,fa.getSelectedIndex());fa.setSelectedIndex(0);}updateState();});
        enableSf.addActionListener(e->{if(enableSf.isSelected())sf.setSelectedIndex(rememberedSf);else{rememberedSf=Math.max(1,sf.getSelectedIndex());sf.setSelectedIndex(0);}updateState();});
        fa.addActionListener(e->{updateState();});sf.addActionListener(e->{updateState();});
        run.addActionListener(e->start());stop.addActionListener(e->{if(activeEngine!=null)activeEngine.requestPause();log.appendLine("Pause requested; Stop cancels the active model immediately.");updateState();});
        cancelButton.addActionListener(e->{if(!busy)return;stopping=true;if(activeEngine!=null)activeEngine.requestStop();progress.setString("Stopping - discarding incomplete plane...");log.appendLine("Stopping active inference. Completed planes are retained.");updateState();});

        refresh=new javax.swing.Timer(400,e->{refreshImages();updateState();});refresh.start();refreshImages();updateState();
        bindReviewKeys(frame.getRootPane());
        log.appendLine("Load an image/folder in either viewer. Load a different folder in the other viewer for separate inputs; use Load image / folder > Use this input in both viewers to share a multichannel source. Choose channels with C.");
        if(!Boolean.getBoolean("filadh.layoutTest"))frame.setVisible(true);
    }
    private boolean loadingInput(){return busy||loading||faViewer.isLoading()||sfViewer.isLoading();}
    private ImageSelectionPanel viewer(int role){return role==0?faViewer:sfViewer;}
    private void openInput(File input){openInputs(Collections.singletonList(input));}
    /** Explicit shared import, retained for macros/tests and the share-input workflow. */
    private void openInputs(List<File> selected){if(loadingInput())return;try{List<File> files=sourceFiles(selected);loadRoles(new int[]{0,1},new List[]{files,files},new int[]{0,0},false);}catch(Exception e){log.appendLine(e.getMessage());}}
    private List<File> sourceFiles(List<File> selected){List<File> files=ClassifierSources.expand(selected);for(File file:files)if(!BatchEngine.supported(file))throw new IllegalArgumentException("Choose a microscopy image supported by FilAdh: "+file.getName());return files;}
    private void openRole(int role,List<File> selected){if(loadingInput()||BatchEngine.isRunning())return;try{List<File> list=sourceFiles(selected);List<File>[] next=roleFiles.clone();next[role]=list;int[] positions=roleIndex.clone();positions[role]=0;if(viewer(1-role).getImage()==null&&roleFiles[1-role].isEmpty()){next[1-role]=list;positions[1-role]=0;loadRoles(new int[]{0,1},next,positions,false);}else loadRoles(new int[]{role},next,positions,false);}catch(Exception e){log.appendLine(e.getMessage());}}
    private void shareInput(int role){if(loadingInput()||BatchEngine.isRunning()||viewer(role).getImage()==null)return;syncing=true;try{ImageSelectionPanel source=viewer(role),other=viewer(1-role);other.setSeriesImages(source.seriesImages(),source.selectedSeries());roleFiles[1-role]=roleFiles[role];roleIndex[1-role]=roleIndex[role];sharedInputs=true;collectionFiles=roleFiles[role];collectionIndex=roleIndex[role];ensureDistinctChannels(role);}finally{syncing=false;}refreshPairs();releaseUnused(false);updateState();log.appendLine("Both viewers use this input. The displayed channels will be analysed; check them before Run.");}
    /** A multichannel acquisition replaces stale previews in both analysis viewers. */
    private void shareMultichannelSource(int role) {
        ImageSelectionPanel source=viewer(role),other=viewer(1-role);
        other.setSeriesImages(source.seriesImages(),source.selectedSeries());
        roleFiles[1-role]=roleFiles[role];roleIndex[1-role]=roleIndex[role];
        sharedInputs=true;collectionFiles=roleFiles[role];collectionIndex=roleIndex[role];
        inputFolder=roleFiles[role].isEmpty()?null:roleFiles[role].get(roleIndex[role]).getParentFile();
        ensureDistinctChannels(role);
    }
    private boolean sameDisplayedSource(){ImagePlus a=faViewer.getImage(),b=sfViewer.getImage();if(a==null||b==null)return false;if(a==b)return true;if(roleFiles[0].isEmpty()||roleFiles[1].isEmpty())return false;try{return roleFiles[0].get(roleIndex[0]).getCanonicalFile().equals(roleFiles[1].get(roleIndex[1]).getCanonicalFile());}catch(java.io.IOException e){return false;}}
    private void ensureDistinctChannels(int keepRole){if(!sameDisplayedSource())return;ImagePlus image=viewer(keepRole).getImage();int channel=viewer(keepRole).assignedChannel();if(image.getNChannels()>1&&channel>0&&channel==viewer(1-keepRole).assignedChannel())viewer(1-keepRole).setChannel(channel==1?2:1);}
    private void refreshPairs(){matchedInputs=Collections.emptyList();pairingError=null;if(!sharedInputs&&fa.getSelectedIndex()>0&&sf.getSelectedIndex()>0){if(!roleFiles[0].isEmpty()&&!roleFiles[1].isEmpty())try{matchedInputs=SegmentationSources.pairs(roleFiles[0],roleFiles[1]);}catch(IllegalArgumentException e){pairingError=e.getMessage();}else if(roleFiles[0].size()>1||roleFiles[1].size()>1)pairingError="For a collection, load saved inputs in both viewers.";}}
    private boolean alignPair(){if(sharedInputs||matchedInputs.isEmpty())return false;File current=roleFiles[0].get(roleIndex[0]);for(SegmentationSources.Pair pair:matchedInputs)if(pair.fa.equals(current)){int index=roleFiles[1].indexOf(pair.sf);if(index!=roleIndex[1]){int[] next=roleIndex.clone();next[1]=index;loadRoles(new int[]{0,1},roleFiles.clone(),next,true);return true;}break;}return false;}
    private void navigate(int direction){navigateRole(0,direction);}
    private void navigateRole(int role,int direction){if(loadingInput()||BatchEngine.isRunning())return;int[] next=roleIndex.clone();int[] roles={role};if(sharedInputs){next[0]=next[1]=roleIndex[role]+direction;roles=new int[]{0,1};}else if(!matchedInputs.isEmpty()){int index=-1;File current=roleFiles[0].get(roleIndex[0]);for(int i=0;i<matchedInputs.size();i++)if(matchedInputs.get(i).fa.equals(current))index=i;int target=index+direction;if(target<0||target>=matchedInputs.size())return;SegmentationSources.Pair pair=matchedInputs.get(target);next[0]=roleFiles[0].indexOf(pair.fa);next[1]=roleFiles[1].indexOf(pair.sf);roles=new int[]{0,1};}else next[role]+=direction;for(int r:roles)if(next[r]<0||next[r]>=roleFiles[r].size())return;loadRoles(roles,roleFiles.clone(),next,true);}
    private void loadCollection(List<File> files,int target,boolean keepChannels){loadRoles(new int[]{0,1},new List[]{files,files},new int[]{target,target},keepChannels);}
    private void loadRoles(int[] roles,List<File>[] lists,int[] target,boolean keepChannels){
        int[] channels={keepChannels?faViewer.assignedChannel():0,keepChannels?sfViewer.assignedChannel():0};loading=true;progress.setIndeterminate(true);progress.setString("Opening images...");updateState();
        new SwingWorker<Map<File,ImagePlus[]>,Void>(){
            protected Map<File,ImagePlus[]> doInBackground()throws Exception{Map<File,ImagePlus[]> opened=new LinkedHashMap<File,ImagePlus[]>();try{for(int role:roles){File file=lists[role].get(target[role]);if(!opened.containsKey(file)){ImagePlus[] series=BatchEngine.browse(file);for(ImagePlus image:series)image.setProperty("FilAdh.SourcePath",file.getAbsolutePath());opened.put(file,series);}}return opened;}catch(Exception e){for(ImagePlus[] series:opened.values())for(ImagePlus image:series)image.close();throw e;}}
            protected void done(){try{Map<File,ImagePlus[]> opened=get();if(closing){for(ImagePlus[] batch:opened.values())for(ImagePlus image:batch){image.changes=false;image.close();image.flush();}return;}syncing=true;try{for(int role:roles){ImagePlus[] images=opened.get(lists[role].get(target[role]));Collections.addAll(owned,images);viewer(role).setSeriesImages(images);if(channels[role]>0&&channels[role]<=images[0].getNChannels())viewer(role).setChannel(channels[role]);roleFiles[role]=lists[role];roleIndex[role]=target[role];}if(roles.length==1 && viewer(roles[0]).getImage().getNChannels()>1)shareMultichannelSource(roles[0]);sharedInputs=faViewer.getImage()==sfViewer.getImage()&&roleFiles[0].equals(roleFiles[1]);if(!keepChannels)ensureDistinctChannels(roles.length==1?1-roles[0]:0);collectionFiles=roleFiles[0];collectionIndex=roleIndex[0];inputFolder=roleFiles[0].isEmpty()?null:roleFiles[0].get(0).getParentFile();}finally{syncing=false;}refreshPairs();log.appendLine(sharedInputs?"Shared input loaded. Check the displayed channels before Run.":pairingError==null?"Separate inputs loaded; matching sample names move together.":pairingError);}catch(Exception e){Throwable cause=e.getCause()==null?e:e.getCause();log.appendLine("Could not open; previous previews retained: "+cause.getMessage());}finally{loading=false;progress.setIndeterminate(false);if(closing)finishClose();else{releaseUnused(false);if(!alignPair())updateState();}}}
        }.execute();
    }
    private void clearCollection(){roleFiles[0]=roleFiles[1]=Collections.emptyList();roleIndex[0]=roleIndex[1]=0;collectionFiles=Collections.emptyList();collectionIndex=0;inputFolder=null;}
    private void clearRole(int role){roleFiles[role]=Collections.emptyList();roleIndex[role]=0;sharedInputs=viewer(1-role).getImage()==null;collectionFiles=roleFiles[0];collectionIndex=roleIndex[0];refreshPairs();}
    private void releaseUnused(boolean closing){
        Set<ImagePlus> used=Collections.newSetFromMap(new IdentityHashMap<ImagePlus,Boolean>());
        if(!closing){Collections.addAll(used,faViewer.seriesImages());Collections.addAll(used,sfViewer.seriesImages());}
        for(Iterator<ImagePlus> it=owned.iterator();it.hasNext();){ImagePlus image=it.next();if(!used.contains(image)){if(!ReviewSession.isReviewed(image)){image.changes=false;image.close();image.flush();}it.remove();}}
    }
    private File effectiveOutput(){
        if(outputFolder!=null)return outputFolder;
        File parent=fa.getSelectedIndex()==0&&!roleFiles[1].isEmpty()?roleFiles[1].get(0).getParentFile():inputFolder;ImagePlus image=selectedImage();
        if(parent==null&&image!=null){Object path=image.getProperty("FilAdh.SourcePath");if(path!=null)parent=RunConfig.path(path.toString()).getAbsoluteFile().getParentFile();else if(image.getOriginalFileInfo()!=null&&image.getOriginalFileInfo().directory!=null)parent=new File(image.getOriginalFileInfo().directory);}
        return parent==null?null:new File(parent,"FilAdh-results");
    }
    private boolean ensureOutput(){if(effectiveOutput()!=null)return true;String path=new DirectoryChooser("Save FilAdh results").getDirectory();if(path==null)return false;outputFolder=RunConfig.path(path);return true;}
    private void bindReviewKeys(JRootPane root){root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(KeyEvent.VK_Y,InputEvent.CTRL_DOWN_MASK),"filadh.redo");root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(KeyEvent.VK_Z,InputEvent.CTRL_DOWN_MASK),"filadh.undo");root.getActionMap().put("filadh.undo",new AbstractAction(){public void actionPerformed(ActionEvent e){if(!(KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner() instanceof javax.swing.text.JTextComponent)){ReviewSession.undoCurrent();updateState();}}});root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(KeyEvent.VK_Z,InputEvent.CTRL_DOWN_MASK|InputEvent.SHIFT_DOWN_MASK),"filadh.redo");root.getActionMap().put("filadh.redo",new AbstractAction(){public void actionPerformed(ActionEvent e){if(!(KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner() instanceof javax.swing.text.JTextComponent)){ReviewSession.redoCurrent();updateState();}}});}
    private JMenuBar menu() {
        JMenuBar bar=new JMenuBar();JMenu options=new JMenu("Settings");bar.add(options);
        JMenuItem params=new JMenuItem("Analysis settings...");params.addActionListener(e->parameters());options.add(params);
        JMenuItem columns=new JMenuItem("CSV columns...");columns.addActionListener(e->columns());options.add(columns);
        JMenuItem macro=new JMenuItem("Save macro for these settings...");macro.addActionListener(e->saveMacro());options.add(macro);
        JMenu review=new JMenu("Review");bar.add(review);JMenuItem undo=new JMenuItem("Undo correction"),redo=new JMenuItem("Redo correction"),rois=new JMenuItem("ROI Manager...");undo.addActionListener(e->{ReviewSession.undoCurrent();updateState();});redo.addActionListener(e->{ReviewSession.redoCurrent();updateState();});rois.addActionListener(e->ReviewSession.showRoiManager());undo.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_Z,InputEvent.CTRL_DOWN_MASK));redo.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_Y,InputEvent.CTRL_DOWN_MASK));review.add(undo);review.add(redo);review.addSeparator();review.add(rois);
        JMenu help=new JMenu("Help");bar.add(help);JMenuItem about=new JMenuItem("Workflow and series");help.add(about);about.addActionListener(e->IJ.showMessage("FilAdh","Open an image or folder from either viewer, use the active Fiji image, or drop a file/folder. Set analyses ON/OFF beside their titles. Classification runs automatically when both are ON. The default results folder is FilAdh-results beside the source; change it in Analysis settings.\n\nA series is one field/position inside a file. Z slices and time frames are separate dimensions.\n\nRun saves original + positioned ROIs, labels, selected CSV columns and ROI ZIPs.\nDelete in Fiji's ROI Manager to remove an object; CSVs and masks save automatically.\nClass changes are available in the fibre table. ROIs are locked to segmentation geometry.\n\nFiner pixel sampling is downscaled for the model. Coarser sampling can reduce accuracy.\nStop cancels the active native model. Completed planes are retained; the incomplete plane is discarded."));return bar;
    }
    private void refreshImages() {
        int selected=images.getSelectedItem()==null?-1:((ImageChoice)images.getSelectedItem()).id;
        int[] ids=WindowManager.getIDList();List<ImageChoice> next=new ArrayList<ImageChoice>();
        if(ids!=null) for(int id:ids){ImagePlus image=WindowManager.getImage(id);if(image!=null && image.getProperty("FilAdh.ResultType")==null && !image.getTitle().startsWith("FA labels") && !image.getTitle().startsWith("Actin labels") && !image.getTitle().startsWith("Fibre classes"))next.add(new ImageChoice(id,image.getTitle()));}
        boolean same=next.size()==images.getItemCount();if(same)for(int i=0;i<next.size();i++)if(next.get(i).id!=images.getItemAt(i).id || !next.get(i).title.equals(images.getItemAt(i).title))same=false;
        if(same)return;
        images.removeAllItems();for(ImageChoice choice:next){images.addItem(choice);if(choice.id==selected)images.setSelectedItem(choice);}

    }
    private ImagePlus selectedImage(){if(faViewer!=null){ImagePlus image=fa.getSelectedIndex()>0?faViewer.getImage():sfViewer.getImage();if(image!=null && image.getProcessor()!=null)return image;}return null;}
    private void viewerChanged(ImageSelectionPanel changed,ImageSelectionPanel paired,JComboBox<String> channel) {
        if(syncing)return;syncing=true;
        try {
            boolean newSource=changed.getImage()!=paired.getImage();
            
            
            if(newSource && (sharedInputs || changed.getImage()!=null && changed.getImage().getNChannels()>1)) {
                if(changed.getImage()!=null && changed.getImage().getNChannels()>1)shareMultichannelSource(changed==faViewer?0:1);
                else paired.setSeriesImages(changed.seriesImages(),changed.selectedSeries());
                ensureDistinctChannels(changed==faViewer?0:1);
            }
            paired.setPlane(changed.selectedSlice(),changed.selectedFrame());
        } finally{syncing=false;}
        refreshPairs();releaseUnused(false);updateState();
    }
    private void updateState() {
        if(images==null||faViewer==null)return;
        boolean locked=busy||loading||BatchEngine.isRunning()||faViewer.isLoading()||sfViewer.isLoading();
        ImagePlus image=selectedImage();boolean both=fa.getSelectedIndex()>0&&sf.getSelectedIndex()>0;
        enableFa.setEnabled(!locked);enableSf.setEnabled(!locked);
        enableFa.setSelected(fa.getSelectedIndex()>0);enableSf.setSelected(sf.getSelectedIndex()>0);
        undoButton.setEnabled(!busy&&ReviewSession.canUndoCurrent());redoButton.setEnabled(!busy&&ReviewSession.canRedoCurrent());parametersButton.setEnabled(!locked);metricsButton.setEnabled(!locked);
        zStack.setEnabled(!locked);timeSeries.setEnabled(!locked);filePositions.setEnabled(!locked);
        faViewer.setAnalysisEnabled(fa.getSelectedIndex()>0);sfViewer.setAnalysisEnabled(sf.getSelectedIndex()>0);
        faViewer.setControlsEnabled(!locked);sfViewer.setControlsEnabled(!locked);viewers.revalidate();
        for(int role=0;role<2;role++){List<File> list=roleFiles[role];File displayed=list.isEmpty()?null:list.get(roleIndex[role]);viewer(role).setInputFolder(displayed==null?null:displayed.getParentFile());viewer(role).setCollectionPosition(roleIndex[role],list.size(),roleIndex[role]>0,roleIndex[role]+1<list.size());}
        refreshPairs();String rangeError=rangeError();
        boolean input=image!=null;
        run.setToolTipText((processCollection?"Process the loaded collection":"Process the displayed image")+" using the Z/time/position choices in Analysis settings. Single-channel images use channel 1 in each enabled analysis.");
        boolean paused=busy&&BatchEngine.isPaused();
        run.setText(paused?"Resume":"Run");run.setEnabled(!stopping&&(paused||(!locked&&input&&(!processCollection||pairingError==null)&&rangeError==null&&(fa.getSelectedIndex()>0||sf.getSelectedIndex()>0)&&(fa.getSelectedIndex()==0||faViewer.assignedChannel()>0)&&(sf.getSelectedIndex()==0||sfViewer.assignedChannel()>0)&&(!both||!sameDisplayedSource()||image.getNChannels()==1||faViewer.assignedChannel()!=sfViewer.assignedChannel()))));
        stop.setText("");stop.setIcon(new ControlIcon(1));stop.setToolTipText("Pause after the current stage; use Run to resume");stop.getAccessibleContext().setAccessibleName("Pause processing");stop.setEnabled(busy&&!paused&&!stopping);
        cancelButton.setToolTipText("Stop now: cancel active inference and discard the incomplete plane");cancelButton.setEnabled(busy&&!stopping);
        if(stopping)progress.setString("Stopping - cleaning up...");
        else if(!locked)progress.setString(processCollection&&pairingError!=null?"Inputs are not paired - see Log":rangeError!=null?rangeError:image==null?"Open an image to start":((fa.getSelectedIndex()>0&&faViewer.assignedChannel()==0)||(sf.getSelectedIndex()>0&&sfViewer.assignedChannel()==0))?"Choose channels with C, then Run":run.isEnabled()?"Ready":"Check analysis and channels");
        else if(!busy&&!loading&&BatchEngine.isRunning())progress.setString("Another analysis is running");
        progress.setToolTipText(processCollection&&pairingError!=null?pairingError:rangeError);
        if(paused&&!stopping){progress.setString("Paused / pause requested");status.setText("Resume with Run, or cancel now with Stop.");}
    }
    private String rangeError(){ImageSelectionPanel v=fa.getSelectedIndex()>0?faViewer:sfViewer;ImagePlus image=v.getImage();if(image==null)return null;try{RunConfig c=new RunConfig();scopeSettings.copyRangesTo(c);c.allZ=zStack.isSelected();c.allT=timeSeries.isSelected();c.allSeries=filePositions.isSelected();c.z=v.selectedSlice();c.t=v.selectedFrame();c.series=v.selectedSeries();c.zBounds(image.getNSlices());c.tBounds(image.getNFrames());c.seriesBounds(v.seriesCount());return null;}catch(IllegalArgumentException e){return "Range exceeds input - review Analysis settings";}}

    private RunConfig config() {
        RunConfig c=new RunConfig();c.settings=settings.copy();c.rescale=rescale;c.targetPixel=targetPixel;c.settings.showResults=false;c.settings.showIntermediate=false;c.review=reviewResults;
        ImageSelectionPanel selected=fa.getSelectedIndex()>0?faViewer:sfViewer;ImagePlus source=selected.getImage();
        int role=fa.getSelectedIndex()>0?0:1;List<File> active=roleFiles[role];
        if(!sharedInputs&&fa.getSelectedIndex()>0&&sf.getSelectedIndex()>0){
            if(!roleFiles[0].isEmpty()&&!roleFiles[1].isEmpty()){c.faFiles=(processCollection?roleFiles[0]:Collections.singletonList(roleFiles[0].get(roleIndex[0]))).toArray(new File[0]);c.sfFiles=(processCollection?roleFiles[1]:Collections.singletonList(roleFiles[1].get(roleIndex[1]))).toArray(new File[0]);}
            else{c.faImages=faViewer.seriesImages();c.sfImages=sfViewer.seriesImages();}
        }else if(!active.isEmpty())c.files=(processCollection?active:Collections.singletonList(active.get(roleIndex[role]))).toArray(new File[0]);
        else if(source!=null&&source.getProperty("FilAdh.SourcePath")!=null)c.input=new File(source.getProperty("FilAdh.SourcePath").toString());else c.image=source;
        c.allowSharedChannel=source!=null&&source.getNChannels()==1;
        c.output=effectiveOutput();c.pixelOverrides.putAll(pixelOverrides);c.settings.useManualPixelSize=false;c.faChannel=fa.getSelectedIndex()>0?faViewer.assignedChannel():0;c.sfChannel=sf.getSelectedIndex()>0?sfViewer.assignedChannel():0;c.classify=c.faChannel>0&&c.sfChannel>0;
        c.allZ=zStack.isSelected();c.allT=timeSeries.isSelected();c.allSeries=filePositions.isSelected();c.series=selected.selectedSeries();c.z=selected.selectedSlice();c.t=selected.selectedFrame();scopeSettings.copyRangesTo(c);
        return c;
    }
    private void start() {
        if(busy&&BatchEngine.isPaused()){BatchEngine.resumeCurrent();updateState();return;}
        if(busy||loading||faViewer.isLoading()||sfViewer.isLoading())return;
        if(!ensureOutput())return;
        final RunConfig c;
        try{c=config();c.validate();}catch(Exception e){if(!Boolean.getBoolean("filadh.layoutTest"))IJ.showMessage("FilAdh",e.getMessage());return;}
        log.appendLine("Saving to: "+c.output.getAbsolutePath());
        busy=true;stopping=false;activeEngine=new BatchEngine((done,total,stage)->SwingUtilities.invokeLater(()->{if(!stopping){progress.setIndeterminate(false);progress.setValue(100*done/Math.max(1,total));progress.setString(done+" / "+total+" planes");status.setText(stage);status.setToolTipText(stage);}}),log::appendLine);updateState();progress.setIndeterminate(true);
        if(Recorder.record){if(c.faImages==null)Recorder.recordString(macro(c));else log.appendLine("To record a reusable macro for separate inputs, save and load both source files first.");}
        new SwingWorker<File,Void>() {
            protected File doInBackground(){return activeEngine.run(c);}
            protected void done(){busy=false;if(closing){try{get();}catch(Exception e){log.appendLine("Closed: "+e);}activeEngine=null;finishClose();return;}boolean wasStopped=stopping;stopping=false;activeEngine=null;progress.setIndeterminate(false);try{File out=get();status.setToolTipText(out.getAbsolutePath());log.appendLine((wasStopped?"Stopped. Correct inputs/settings and Run again. Completed output: ":"Saved: ")+out.getAbsolutePath());}catch(Exception e){Throwable cause=e.getCause()==null?e:e.getCause();status.setText("Failed - see Log for details");log.appendLine(cause.toString());if(!Boolean.getBoolean("filadh.layoutTest"))IJ.showMessage("FilAdh",cause.getMessage());}updateState();}
        }.execute();
    }
    private void parameters() {
        if(busy)return;
        ImageSelectionPanel viewer=fa.getSelectedIndex()>0?faViewer:sfViewer;
        ImagePlus image=viewer.getImage();File file=image!=null&&image.getProperty("FilAdh.SourcePath")!=null?RunConfig.path(image.getProperty("FilAdh.SourcePath").toString()):null;
        String key=RunConfig.pixelKey(file,image,viewer.selectedSeries());
        RunConfig scope=new RunConfig();scopeSettings.copyRangesTo(scope);scope.z=viewer.selectedSlice();scope.t=viewer.selectedFrame();scope.series=viewer.selectedSeries();
        ParametersPanel panel=new ParametersPanel(settings,rescale,targetPixel,zStack.isSelected(),timeSeries.isSelected(),filePositions.isSelected(),image,viewer.selectedSeries(),pixelOverrides.get(key),scope,Math.max(1,viewer.seriesCount()),effectiveOutput());
        if(!sharedInputs&&fa.getSelectedIndex()>0&&sf.getSelectedIndex()>0&&sfViewer.getImage()!=null){ImagePlus extra=sfViewer.getImage();File extraFile=extra.getProperty("FilAdh.SourcePath")==null?null:RunConfig.path(extra.getProperty("FilAdh.SourcePath").toString());String extraKey=RunConfig.pixelKey(extraFile,extra,sfViewer.selectedSeries());panel.addPixelInput("Actin input pixel size",extra,sfViewer.selectedSeries(),pixelOverrides.get(extraKey),extraKey);}
        panel.setShowReview(reviewResults);panel.setFileSelection(processCollection,Math.max(roleFiles[0].size(),roleFiles[1].size()));
        File shownOutput=effectiveOutput();
        while(JOptionPane.showConfirmDialog(frame,panel.scrollPane(),"FilAdh analysis settings",JOptionPane.OK_CANCEL_OPTION,JOptionPane.PLAIN_MESSAGE)==JOptionPane.OK_OPTION) {
            try {
                applyParameters(panel,shownOutput,key);
                return;
            }catch(IllegalArgumentException e){JOptionPane.showMessageDialog(frame,e.getMessage(),"Analysis settings",JOptionPane.ERROR_MESSAGE);}
        }
    }
    private void applyParameters(ParametersPanel panel,File shownOutput,String key){
        panel.validateValues();processCollection=panel.processCollection();reviewResults=panel.showReview();if(!Objects.equals(shownOutput,panel.outputFolder()))outputFolder=panel.outputFolder();settings=panel.settings();rescale=panel.rescale();targetPixel=panel.target();
        zStack.setSelected(panel.allZ());timeSeries.setSelected(panel.allT());filePositions.setSelected(panel.allSeries());panel.copyRangesTo(scopeSettings);
        double[] xy=panel.pixelSize();if(xy==null)pixelOverrides.remove(key);else pixelOverrides.put(key,xy);if(panel.additionalPixelKey()!=null){double[] extra=panel.additionalPixelSize();if(extra==null)pixelOverrides.remove(panel.additionalPixelKey());else pixelOverrides.put(panel.additionalPixelKey(),extra);}
    }
    private void columns() {
        if(busy)return;List<String> selected=MeasurementSelectionDialog.show(frame,settings.selectedMeasurementColumns);
        if(selected==null)return;if(selected.isEmpty()){JOptionPane.showMessageDialog(frame,"Select at least one CSV field.");return;}
        settings.selectedMeasurementColumns=selected;
    }
    private void saveMacro() {
        if(busy)return;if(config().faImages!=null){if(!Boolean.getBoolean("filadh.layoutTest"))IJ.showMessage("FilAdh","Save and load both separate inputs before exporting a reusable macro.");return;}if(!ensureOutput())return;SaveDialog d=new SaveDialog("Save ImageJ macro","FilAdh_run",".ijm");if(d.getFileName()==null)return;
        AtomicFiles.text(new File(d.getDirectory(),d.getFileName()),"// Open an image first, or set input=[folder path].\n"+macro(config()));
    }
    private static String macro(RunConfig c) {
        String options=(c.files!=null?"input_files=["+c.encodedFiles()+"] ":c.input==null?"":"input=["+c.input.getAbsolutePath().replace('\\','/')+"] ")+"allow_shared_channel="+c.allowSharedChannel+" output=["+c.output.getAbsolutePath().replace('\\','/')+"] fa_channel="+c.faChannel+" sf_channel="+c.sfChannel+" classify="+c.classify+" review="+c.review+" all_series="+c.allSeries+" series="+c.series+" all_z="+c.allZ+" z="+c.z+" all_t="+c.allT+" t="+c.t+" rescale="+c.rescale+" target_pixel_um="+c.targetPixel+" fa_threshold="+c.settings.faThreshold+" sf_threshold="+c.settings.sfThreshold+" fa_min_area_um2="+c.settings.faMinimumAreaMicron2+" sf_min_length_um="+c.settings.sfMinimumSkeletonLengthMicron+" columns=["+String.join(",",c.settings.selectedMeasurementColumns)+"]";
        if(c.faFiles!=null)options+=" fa_files=["+RunConfig.encodeFiles(c.faFiles)+"] sf_files=["+RunConfig.encodeFiles(c.sfFiles)+"]";
        if(c.settings.useManualPixelSize)options+=" pixel_um="+c.settings.manualPixelWidthMicron+" pixel_x_um="+c.settings.manualPixelWidthMicron+" pixel_y_um="+c.settings.manualPixelHeightMicron;
        options+=c.rangeOptions();
        if(!c.pixelOverrides.isEmpty())options+=" pixel_overrides=["+c.encodedPixelOverrides()+"]";
        return "run(\"FilAdh\", \""+options.replace("\"","\\\"")+"\");\n";
    }
    public static final class HistoryIcon implements Icon {
        final boolean redo;public HistoryIcon(boolean redo){this.redo=redo;}
        public int getIconWidth(){return 26;}public int getIconHeight(){return 24;}
        public void paintIcon(Component c,Graphics g,int x,int y){Graphics2D p=(Graphics2D)g.create();try{p.translate(x,y);if(redo){p.translate(26,0);p.scale(-1,1);}p.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);p.setColor(c.isEnabled()?new Color(35,85,120):new Color(160,160,160));p.setStroke(new BasicStroke(2.6f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));p.drawArc(5,7,17,14,-80,250);p.fillPolygon(new int[]{2,11,6},new int[]{9,4,15},3);}finally{p.dispose();}}
    }
    public static final class ControlIcon implements Icon {
        final int type;public ControlIcon(int type){this.type=type;}
        public int getIconWidth(){return 24;}public int getIconHeight(){return 24;}
        public void paintIcon(Component c,Graphics g,int x,int y){g.setColor(c.isEnabled()?new Color(45,85,120):new Color(155,155,155));if(type==0)g.fillPolygon(new int[]{x+4,x+4,x+21},new int[]{y+2,y+22,y+12},3);else if(type==1){g.fillRect(x+4,y+3,6,18);g.fillRect(x+14,y+3,6,18);}else g.fillRect(x+4,y+4,17,17);}
    }
    private static final class ImageChoice {
        final int id;final String title;ImageChoice(int id,String title){this.id=id;this.title=title;}
        public String toString(){return title;}
    }
    public static void largeFont(Component component) {
        if(component instanceof JScrollPane)UiLayout.styleScrollPane((JScrollPane)component);
        Font f=component.getFont();
        if(f!=null) component.setFont(f.deriveFont(Math.max(18f,f.getSize2D())));
        if(component instanceof Container)for(Component child:((Container)component).getComponents())largeFont(child);
        if(component instanceof JMenu)for(Component child:((JMenu)component).getMenuComponents())largeFont(child);
    }
    private final class WidthPanel extends JPanel implements Scrollable {
        WidthPanel(){super(new GridBagLayout());}
        public Dimension getMinimumSize(){
            int height=0;for(Component child:viewers.getComponents())if(child instanceof ImageSelectionPanel)height=Math.max(height,((ImageSelectionPanel)child).minimumViewerHeight());
            Insets insets=getInsets();int heading=getComponentCount()>0?getComponent(0).getPreferredSize().height:50;
            return new Dimension(1,insets.top+insets.bottom+heading+height+8);
        }
        public Dimension getPreferredSize(){return new Dimension(getWidth()>0?getWidth():950,getMinimumSize().height);}
        public Dimension getPreferredScrollableViewportSize(){return getPreferredSize();}
        public int getScrollableUnitIncrement(Rectangle r,int orientation,int direction){return 24;}
        public int getScrollableBlockIncrement(Rectangle r,int orientation,int direction){return Math.max(24,r.height-40);}
        public boolean getScrollableTracksViewportWidth(){return true;}
        public boolean getScrollableTracksViewportHeight(){return getParent() instanceof JViewport&&getParent().getHeight()>=getMinimumSize().height;}
    }
}
