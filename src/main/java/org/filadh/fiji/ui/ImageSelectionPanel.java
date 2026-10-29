package org.filadh.fiji.ui;

import ij.ImagePlus;
import ij.WindowManager;
import ij.measure.Calibration;
import ij.process.ImageProcessor;
import java.awt.AlphaComposite;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Composite;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.awt.image.BufferedImage;
import java.awt.image.ColorModel;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollBar;
import javax.swing.JToggleButton;
import org.filadh.fiji.io.BioFormatsLoader;
import org.filadh.fiji.ui.LogPanel;
import org.filadh.fiji.ui.NativeFileChooser;
import org.filadh.fiji.ui.SourceCycle;

public final class ImageSelectionPanel
extends JPanel {
    private volatile boolean disposed;
    private static final int ROLE_ROW_HEIGHT = 36;
    private static final int SOURCE_BUTTON_HEIGHT = 38;
    private static final int TITLE_ROW_HEIGHT = 40;
    private static final int FOOTER_ROW_HEIGHT = 0;
    private static final double MIN_ZOOM = 1.0;
    private static final double MAX_ZOOM = 16.0;
    private static final double ZOOM_STEP = 1.25;
    private static final double DISPLAY_LOW_PERCENTILE = 0.005;
    private static final double DISPLAY_HIGH_PERCENTILE = 0.995;
    private static final int MAX_DISPLAY_SAMPLES = 65536;
    private static final String CONTRAST_BADGE = "Display contrast";
    private final String role;
    private File inputFolder;
    private final AnalysisSwitch analysis;
    private boolean analysisEnabled=true,controlsEnabled=true;
    private Runnable shareInputListener;
    private Runnable singleImageListener=()->{};
    private final LogPanel log;
    private final JButton activeButton = new JButton("Active Image");
    private final JButton browseButton = new JButton("Load image / folder...");
    private final JLabel titleLabel = new JLabel("No image selected", 0);
    private final JButton previousButton = new JButton("<");
    private final JButton nextButton = new JButton(">");
    private final JButton helpButton = new JButton("?");
    private final PreviewCanvas preview = new PreviewCanvas();
    private final PlaneControls controls = new PlaneControls();
    private final JPanel zoomBar = new JPanel(new FlowLayout(1, 3, 2));
    private final JButton zoomOutButton = new JButton("\u2212");
    private final JButton fitButton = new JButton("Fit");
    private final JButton zoomInButton = new JButton("+");
    private final JLabel zoomLabel = new JLabel("100%", 0);
    private final JLabel roleLabel;
    private final JLabel footerLabel = new JLabel("C1 Z1 T1", 0);
    private ImagePlus image;
    private boolean loading;
    private java.util.function.IntConsumer navigation;
    private java.util.function.Consumer<java.util.List<File>> openFilesListener;
    private int collectionIndex,collectionSize;
    private boolean allowResultInput,maskPreview,keepChannelOnSeries;
    private java.util.function.Consumer<File> openFileListener;
    private ImagePlus[] seriesImages = new ImagePlus[0];
    private Runnable selectionChangedListener = new Runnable(){

        @Override
        public void run() {
        }
    };

    public ImageSelectionPanel(String string, LogPanel logPanel) {
        this.role = string;
        this.analysis=new AnalysisSwitch(string);
        this.log = logPanel;
        this.roleLabel = new JLabel(string, 0);
        this.setLayout(null);
        this.setBackground(Color.BLACK);
        this.titleLabel.setForeground(Color.WHITE);
        this.roleLabel.setForeground(Color.WHITE);
        if (this.roleLabel.getFont() != null) {
            this.roleLabel.setFont(this.roleLabel.getFont().deriveFont(1, Math.max(19.0f, this.roleLabel.getFont().getSize2D() + 3.0f)));
        }
        this.footerLabel.setOpaque(true);
        this.footerLabel.setBackground(javax.swing.UIManager.getColor("Panel.background"));
        this.footerLabel.setForeground(javax.swing.UIManager.getColor("Label.foreground"));
        this.previousButton.setMargin(new Insets(2, 6, 2, 6));
        this.nextButton.setMargin(new Insets(2, 6, 2, 6));
        this.previousButton.setToolTipText("Select the previous open source file");
        this.nextButton.setToolTipText("Select the next open source file");
        this.helpButton.setToolTipText("Explain the image selector and its controls");
        this.helpButton.setMargin(new Insets(2, 7, 2, 7));
        this.activeButton.setMargin(new Insets(2,8,2,8));this.browseButton.setMargin(new Insets(2,8,2,8));
        this.activeButton.setToolTipText("Use the image currently active in Fiji. It must be an original source image.");
        this.browseButton.setToolTipText("Load image files or a folder into this viewer. You can also drop files or folders here.");
        this.zoomBar.setOpaque(false);
        this.zoomOutButton.setMargin(new Insets(1, 8, 1, 8));
        this.fitButton.setMargin(new Insets(1, 8, 1, 8));
        this.zoomInButton.setMargin(new Insets(1, 8, 1, 8));
        this.zoomOutButton.setToolTipText("Zoom out (mouse wheel down)");
        this.fitButton.setToolTipText("Fit the complete image in the available viewer area");
        this.zoomInButton.setToolTipText("Zoom in (mouse wheel up)");
        this.zoomLabel.setForeground(Color.WHITE);
        this.zoomLabel.setPreferredSize(new Dimension(52, 24));
        this.zoomBar.add(this.zoomOutButton);
        this.zoomBar.add(this.fitButton);
        this.zoomBar.add(this.zoomInButton);
        this.zoomBar.add(this.zoomLabel);
        this.add(this.activeButton);
        this.add(this.browseButton);
        this.add(this.titleLabel);
        this.previousButton.setVisible(false);
        this.nextButton.setVisible(false);
        this.helpButton.setVisible(false);
        this.add(this.previousButton);this.add(this.nextButton);this.add(this.zoomBar);
        this.add(this.preview);
        this.add(this.controls);
        this.add(this.roleLabel);
        this.add(this.analysis);
        this.setComponentZOrder(this.browseButton,0);this.setComponentZOrder(this.activeButton,0);
        this.add(this.footerLabel);
        this.activeButton.addActionListener(actionEvent -> this.selectActive());
        this.browseButton.addActionListener(actionEvent -> this.browse());
        this.previousButton.addActionListener(actionEvent -> {if(navigation!=null)navigation.accept(-1);else this.cycle(-1);});
        this.nextButton.addActionListener(actionEvent -> {if(navigation!=null)navigation.accept(1);else this.cycle(1);});
        this.helpButton.addActionListener(actionEvent -> this.showHelp());
        this.zoomOutButton.addActionListener(actionEvent -> this.preview.changeZoom(0.8));
        this.fitButton.addActionListener(actionEvent -> this.preview.fitView());
        this.zoomInButton.addActionListener(actionEvent -> this.preview.changeZoom(1.25));
        javax.swing.TransferHandler drop=new javax.swing.TransferHandler(){
            public boolean canImport(TransferSupport s){return !loading&&isEnabled()&&s.isDataFlavorSupported(java.awt.datatransfer.DataFlavor.javaFileListFlavor);}
            public boolean importData(TransferSupport s){
                if(!canImport(s))return false;
                try{java.util.List<?> files=(java.util.List<?>)s.getTransferable().getTransferData(java.awt.datatransfer.DataFlavor.javaFileListFlavor);if(files.isEmpty())return false;if(openFilesListener!=null){java.util.List<File> selected=new java.util.ArrayList<File>();for(Object f:files)if(f instanceof File)selected.add((File)f);openFilesListener.accept(selected);return true;}File file=(File)files.get(0);if(!file.isFile()&&!file.isDirectory())return false;if(openFileListener!=null)openFileListener.accept(file);else loadFile(file);return true;}
                catch(Exception e){log.appendLine("Drop failed: "+e.getMessage());return false;}
            }
        };
        setTransferHandler(drop);preview.setTransferHandler(drop);
        this.controls.configureSeries(1,1);
    }

    @Override
    public void doLayout() {
        int width=getWidth(),height=getHeight();if(width<=0||height<=0)return;
        int header=36;roleLabel.setBounds(4,0,Math.max(0,width-(analysis.isVisible()?112:8)),header);analysis.setBounds(Math.max(0,width-106),2,102,32);
        boolean empty=image==null;
        titleLabel.setVisible(!empty);zoomBar.setVisible(!empty);controls.setVisible(!empty);
        activeButton.setVisible(!empty||analysisEnabled);browseButton.setVisible(!empty||analysisEnabled);
        if(empty){
            preview.setBounds(0,header,width,Math.max(0,height-header));int buttonWidth=Math.min(230,Math.max(0,width-24)),x=(width-buttonWidth)/2,y=header+Math.max(0,height-header)/2;
            browseButton.setBounds(x,y,buttonWidth,38);activeButton.setBounds(x,y+46,buttonWidth,38);
            controls.setBounds(0,height,width,0);footerLabel.setBounds(0,height,width,0);return;
        }
        int y=header,activeWidth=width*3/10;activeButton.setBounds(0,y,activeWidth,34);browseButton.setBounds(activeWidth,y,width-activeWidth,34);y+=34;
        int arrows=navigation==null?0:88;titleLabel.setBounds(0,y,Math.max(0,width-arrows),32);if(navigation!=null){previousButton.setBounds(width-88,y,44,32);nextButton.setBounds(width-44,y,44,32);}y+=32;
        int zoomHeight=Math.max(28,zoomBar.getPreferredSize().height),controlHeight=controls.getPreferredSize().height;
        zoomBar.setBounds(0,y,width,zoomHeight);y+=zoomHeight;
        int imageHeight=Math.max(0,height-y-controlHeight);preview.setBounds(0,y,width,imageHeight);y+=imageHeight;
        controls.setBounds(0,y,width,controlHeight);footerLabel.setBounds(0,y+controlHeight,width,0);
    }

    public int minimumViewerHeight(){
        return image==null?250:36+34+32+Math.max(28,zoomBar.getPreferredSize().height)+96+controls.getPreferredSize().height;
    }
    public int preferredHeightForWidth(int width){return minimumViewerHeight();}
    public void setInputFolder(File folder){if(java.util.Objects.equals(inputFolder,folder))return;inputFolder=folder;updateSourceTitle();}
    private void updateSourceTitle(){String count=collectionSize>0?"("+(collectionIndex+1)+"/"+collectionSize+") ":"";titleLabel.setText(image==null?"No image selected":count+(inputFolder==null?image.getTitle():inputFolder.getName()+" / "+image.getTitle()));titleLabel.setToolTipText(image==null?null:inputFolder==null?image.getTitle():"Folder: "+inputFolder.getAbsolutePath()+"; preview: "+image.getTitle());}
    /** Drop references to previews and sources; caller owns imported source lifetimes. */
    public void dispose(){disposed=true;selectionChangedListener=()->{};singleImageListener=()->{};openFilesListener=null;openFileListener=null;navigation=null;shareInputListener=null;seriesImages=new ImagePlus[0];image=null;preview.invalidateCache();}
    public AnalysisSwitch analysisSwitch(){return analysis;}
    public void setShareInputListener(Runnable listener){shareInputListener=listener;}
    public void setSingleImageListener(Runnable listener){singleImageListener=listener==null?()->{}:listener;}
    public void setAnalysisEnabled(boolean enabled){if(analysisEnabled==enabled)return;analysisEnabled=enabled;setControlsEnabled(controlsEnabled);revalidate();repaint();preview.repaint();}
    public boolean isAnalysisEnabled(){return analysisEnabled;}

    public ImagePlus getImage() {
        return this.image;
    }

    public void setChannel(int channel) { this.controls.assign(channel); }
    public int assignedChannel(){return controls.channelAssigned ? controls.channel() : 0;}
    public void setChannelRequired(boolean required){controls.channelRequired=required;controls.updateChannelLabel();}
    public boolean isLoading() { return loading; }
    public void setOpenFileListener(java.util.function.Consumer<File> listener){openFileListener=listener;}
    public void setOpenFilesListener(java.util.function.Consumer<java.util.List<File>> listener){openFilesListener=listener;}
    public void setAllowResultInput(boolean allow){allowResultInput=allow;if(allow)activeButton.setToolTipText("Use the image currently selected in Fiji for this input.");}
    public void setActiveImageLabel(String text){activeButton.setText(text);}
    public void setKeepChannelOnSeries(boolean keep){keepChannelOnSeries=keep;}
    public void setSeriesPosition(int position){selectSeries(position);}
    public void setMaskPreview(boolean enabled){maskPreview=enabled;preview.invalidateCache();preview.repaint();}
    public void setNavigationListener(java.util.function.IntConsumer listener){navigation=listener;previousButton.setVisible(listener!=null);nextButton.setVisible(listener!=null);previousButton.setToolTipText("Previous image or matched set");nextButton.setToolTipText("Next image or matched set");revalidate();}
    public void setCollectionPosition(int index,int count,boolean previous,boolean next){collectionIndex=index;collectionSize=count;previousButton.setEnabled(isEnabled()&&previous);nextButton.setEnabled(isEnabled()&&next);updateSourceTitle();}
    public void setPlane(int z,int t) { this.controls.z.setValue(z);this.controls.t.setValue(t); }
    public void setControlsEnabled(boolean enabled) {
        controlsEnabled=enabled;boolean interactive=enabled&&analysisEnabled;
        setEnabled(interactive);analysis.setEnabled(enabled);
        for(Component child:getComponents())if(child!=analysis)child.setEnabled(interactive);
        for(Component child:zoomBar.getComponents())child.setEnabled(interactive&&image!=null);
        previousButton.setEnabled(interactive&&image!=null&&(navigation==null||collectionIndex>0));nextButton.setEnabled(interactive&&image!=null&&(navigation==null||collectionIndex+1<collectionSize));helpButton.setEnabled(enabled);
        controls.c.setEnabled(interactive&&image!=null);
        controls.z.setEnabled(interactive&&image!=null&&image.getNSlices()>1);
        controls.t.setEnabled(interactive&&image!=null&&image.getNFrames()>1);
        controls.s.setEnabled(interactive&&seriesImages.length>1);
    }

    public void setSelectionChangedListener(Runnable runnable) {
        this.selectionChangedListener = runnable == null ? new Runnable(){

            @Override
            public void run() {
            }
        } : runnable;
    }

    public void setImage(ImagePlus imagePlus) {
        if (imagePlus == null) {
            this.setSeriesImages(new ImagePlus[0], 1);
            return;
        }
        int n = this.indexOfSeriesImage(imagePlus);
        if (n >= 0) {
            this.selectSeries(n + 1);
        } else {
            this.setSeriesImages(new ImagePlus[]{imagePlus}, 1);
        }
    }

    public void setSeriesImages(ImagePlus[] imagePlusArray) {
        this.setSeriesImages(imagePlusArray, 1);
    }

    public void setSeriesImages(ImagePlus[] imagePlusArray, int n) {
        ArrayList<ImagePlus> arrayList = new ArrayList<ImagePlus>();
        if (imagePlusArray != null) {
            for (ImagePlus imagePlus : imagePlusArray) {
                if (imagePlus == null) continue;
                arrayList.add(imagePlus);
            }
        }
        this.activeButton.setSelected(false);
        this.seriesImages = arrayList.toArray(new ImagePlus[arrayList.size()]);
        int n2 = Math.max(1, this.seriesImages.length);
        int n3 = Math.max(1, Math.min(n2, n));
        this.controls.configureSeries(n2, n3);
        this.applyImage(this.seriesImages.length == 0 ? null : this.seriesImages[n3 - 1], true);
    }

    private void applyImage(ImagePlus imagePlus, boolean bl) {
        boolean bl2 = this.image == null || imagePlus == null || this.image.getID() != imagePlus.getID();
        this.image = imagePlus;
        if (imagePlus == null) {
            this.titleLabel.setText("No image selected");
            this.titleLabel.setToolTipText(null);
            this.controls.configure(1, 1, 1, true);
            this.controls.clearAssignment();
        } else {
            this.titleLabel.setText(imagePlus.getTitle());
            this.titleLabel.setToolTipText(imagePlus.getTitle());
            this.controls.configure(imagePlus.getNChannels(), imagePlus.getNSlices(), imagePlus.getNFrames(), bl);
            if(bl2)controls.assignVisible();
            if (bl2) {
                this.log.appendLine(this.role + " input: " + imagePlus.getTitle());
                this.log.appendLine("The displayed C is used for " + this.role + "; check it before Run.");
                this.log.appendLine(this.role + " visor: Fiji-style native display. Mouse wheel/buttons zoom; drag to pan when zoomed.");
            }
        }
        this.updateSourceTitle();
        this.preview.invalidateCache();
        this.setControlsEnabled(controlsEnabled);this.revalidate();this.repaint();
        this.updateFooter();
        this.selectionChangedListener.run();
    }

    private int indexOfSeriesImage(ImagePlus imagePlus) {
        if (imagePlus == null) {
            return -1;
        }
        for (int i = 0; i < this.seriesImages.length; ++i) {
            if (this.seriesImages[i] != imagePlus && this.seriesImages[i].getID() != imagePlus.getID()) continue;
            return i;
        }
        return -1;
    }

    private void selectSeries(int n) {
        if (this.seriesImages.length == 0) {
            return;
        }
        int n2 = Math.max(1, Math.min(this.seriesImages.length, n));
        int assigned=assignedChannel();
        this.controls.setSeries(n2);
        this.applyImage(this.seriesImages[n2 - 1], false);
        if(keepChannelOnSeries&&assigned>0&&assigned<=image.getNChannels())setChannel(assigned);
    }

    private void showHelp() {
        String help = "Image viewer\n\nUse active image: select an image already open in Fiji.\nOpen image: load a microscopy file internally using Bio-Formats.\n< / >: previous/next source image.\nMouse wheel and +/-: zoom; drag to pan. Fit restores the complete image.\nC: channel. Z: slice. T: time frame. S: field/position inside a multi-series file.\n\nSwitch an analysis OFF to exclude it from the run. Its viewer stays visible and dimmed.\nRun saves results automatically. Stop waits for the current inference stage.\nOpen a folder to preview its first file and process supported files. Choose Z/time/series ranges in Parameters.\nContrast changes the preview only; measurements use the raw pixels.";
        JOptionPane.showMessageDialog(this,help,this.role + " viewer",JOptionPane.INFORMATION_MESSAGE);
    }
    public int selectedChannel() {
        return this.controls.channel();
    }

    public int selectedSeries() {
        return this.controls.series();
    }

    public int seriesCount() {
        return this.seriesImages.length;
    }

    public ImagePlus[] seriesImages() {
        return (ImagePlus[])this.seriesImages.clone();
    }

    public ImagePlus imageAtSeries(int n) {
        if (this.seriesImages.length == 0) {
            return null;
        }
        int n2 = Math.max(1, Math.min(this.seriesImages.length, n));
        return this.seriesImages[n2 - 1];
    }

    public int selectedSlice() {
        return this.controls.slice();
    }

    public int selectedFrame() {
        return this.controls.frame();
    }

    public int sliceCount() {
        return this.image == null ? 0 : Math.max(1, this.image.getNSlices());
    }

    public int frameCount() {
        return this.image == null ? 0 : Math.max(1, this.image.getNFrames());
    }

    public ImagePlus selectedPlane() {
        return this.selectedPlaneAt(this.selectedSlice(), this.selectedFrame());
    }

    public ImagePlus selectedPlaneAtFrame(int n) {
        return this.selectedPlaneAt(this.selectedSlice(), n);
    }

    public ImagePlus selectedPlaneAt(int n, int n2) {
        return this.selectedPlaneAtSeries(this.selectedSeries(), n, n2);
    }

    public ImagePlus selectedPlaneAtSeries(int n, int n2, int n3) {
        ImagePlus imagePlus = this.imageAtSeries(n);
        if (imagePlus == null) {
            return null;
        }
        int n4 = this.controls.channel();
        n4 = Math.max(1, Math.min(imagePlus.getNChannels(), n4));
        int n5 = Math.max(1, Math.min(imagePlus.getNSlices(), n2));
        int n6 = Math.max(1, Math.min(imagePlus.getNFrames(), n3));
        int n7 = imagePlus.getStackIndex(n4, n5, n6);
        ImageProcessor imageProcessor = imagePlus.getStack().getProcessor(n7).duplicate();
        ImagePlus imagePlus2 = new ImagePlus(String.format("%s_S%d_C%d_Z%d_T%d", imagePlus.getTitle(), n, n4, n5, n6), imageProcessor);
        Calibration calibration = imagePlus.getCalibration();
        if (calibration != null) {
            imagePlus2.setCalibration(calibration.copy());
        }
        return imagePlus2;
    }

    private void selectActive() {
        this.activeButton.setSelected(false);
        ImagePlus imagePlus = WindowManager.getCurrentImage();
        if (imagePlus == null) {
            JOptionPane.showMessageDialog(this, "No active Fiji image.", "FilAdh", 2);
            return;
        }
        if(!allowResultInput&&imagePlus.getProperty("FilAdh.ResultType")!=null){JOptionPane.showMessageDialog(this,"Select the original source image in Fiji.","FilAdh",JOptionPane.INFORMATION_MESSAGE);return;}
        List<ImagePlus> list = this.sourceGroup(imagePlus);
        singleImageListener.run();
        this.setSeriesImages(list.toArray(new ImagePlus[list.size()]), ImageSelectionPanel.indexOf(list, imagePlus) + 1);
    }

    private void browse() {
        javax.swing.JPopupMenu menu=new javax.swing.JPopupMenu();javax.swing.JMenuItem imageItem=new javax.swing.JMenuItem("Load image files..."),folderItem=new javax.swing.JMenuItem("Load image folder...");
        imageItem.addActionListener(e->{if(openFilesListener!=null){java.awt.Window owner=javax.swing.SwingUtilities.getWindowAncestor(this);java.awt.FileDialog dialog=new java.awt.FileDialog(owner instanceof java.awt.Frame?(java.awt.Frame)owner:null,"Select image files",java.awt.FileDialog.LOAD);dialog.setMultipleMode(true);dialog.setVisible(true);File[] files=dialog.getFiles();dialog.dispose();if(files.length>0)openFilesListener.accept(java.util.Arrays.asList(files));}else{ij.io.OpenDialog d=new ij.io.OpenDialog("Select an image for FilAdh",null);if(d.getPath()!=null)openSelection(new File(d.getPath()));}});
        folderItem.addActionListener(e->{String folder=new ij.io.DirectoryChooser("Select an image folder for FilAdh").getDirectory();if(folder!=null)openSelection(new File(folder));});
        menu.add(imageItem);menu.add(folderItem);if(shareInputListener!=null){menu.addSeparator();javax.swing.JMenuItem share=new javax.swing.JMenuItem("Use this input in both viewers");share.setEnabled(image!=null);share.addActionListener(e->shareInputListener.run());menu.add(share);}org.filadh.fiji.FilAdhPlugin.largeFont(menu);menu.show(browseButton,0,browseButton.getHeight());
    }
    private void openSelection(File file){if(openFilesListener!=null)openFilesListener.accept(java.util.Collections.singletonList(file));else if(openFileListener!=null)openFileListener.accept(file);else if(file.isFile())loadFile(file);}
    public void loadFile(final File file) {
        if(loading||disposed)return;
        loading=true;
        log.appendLine("Loading into viewer: "+file.getName());
        setControlsEnabled(false);
        new javax.swing.SwingWorker<ImagePlus[],Void>() {
            protected ImagePlus[] doInBackground()throws Exception {return org.filadh.fiji.v41.BatchEngine.browse(file);}
            protected void done(){
                try {ImagePlus[] opened=get();if(disposed){for(ImagePlus item:opened){item.close();item.flush();}return;}for(ImagePlus image:opened){image.setProperty("FilAdh.SourcePath",file.getAbsolutePath());}setSeriesImages(opened);log.appendLine("Loaded "+opened.length+" position(s) into FilAdh without opening Fiji image windows.");}
                catch(Exception e){JOptionPane.showMessageDialog(ImageSelectionPanel.this,"Could not open: "+file+"\n"+e,"FilAdh",0);}
                finally{loading=false;setControlsEnabled(true);}
            }
        }.execute();
    }

    private List<ImagePlus> openImages() {
        int[] nArray = WindowManager.getIDList();
        ArrayList<ImagePlus> arrayList = new ArrayList<ImagePlus>();
        if (nArray == null) {
            return arrayList;
        }
        for (int n : nArray) {
            ImagePlus imagePlus = WindowManager.getImage((int)n);
            if (imagePlus == null) continue;
            arrayList.add(imagePlus);
        }
        return arrayList;
    }

    private void cycle(int n) {
        List<ImagePlus[]> list = SourceCycle.inputsOnly(this.openSourceGroups());
        if (list.isEmpty()) {
            this.selectActive();
            return;
        }
        int n2 = SourceCycle.index(list, this.image, n);
        this.activeButton.setSelected(false);
        singleImageListener.run();
        this.setSeriesImages(list.get(n2), 1);
    }

    private List<ImagePlus[]> openSourceGroups() {
        LinkedHashMap<String, ArrayList<ImagePlus>> linkedHashMap = new LinkedHashMap<String, ArrayList<ImagePlus>>();
        for (ImagePlus object : this.openImages()) {
            Object object2 = object.getProperty("FilAdh.SourcePath");
            String string = object2 == null ? "image:" + object.getID() : "file:" + object2.toString();
            ArrayList<ImagePlus> arrayList = (ArrayList<ImagePlus>)linkedHashMap.get(string);
            if (arrayList == null) {
                arrayList = new ArrayList<ImagePlus>();
                linkedHashMap.put(string, arrayList);
            }
            arrayList.add(object);
        }
        ArrayList<ImagePlus[]> arrayList = new ArrayList<ImagePlus[]>();
        for (ArrayList<ImagePlus> object2 : linkedHashMap.values()) {
            arrayList.add(object2.toArray(new ImagePlus[object2.size()]));
        }
        return arrayList;
    }

    private List<ImagePlus> sourceGroup(ImagePlus imagePlus) {
        for (ImagePlus[] imagePlusArray : this.openSourceGroups()) {
            if (!ImageSelectionPanel.contains(imagePlusArray, imagePlus)) continue;
            return new ArrayList<ImagePlus>(Arrays.asList(imagePlusArray));
        }
        return new ArrayList<ImagePlus>(Arrays.asList(imagePlus));
    }

    private static boolean contains(ImagePlus[] imagePlusArray, ImagePlus imagePlus) {
        if (imagePlus == null) {
            return false;
        }
        for (ImagePlus imagePlus2 : imagePlusArray) {
            if (imagePlus2 != imagePlus && imagePlus2.getID() != imagePlus.getID()) continue;
            return true;
        }
        return false;
    }

    private static int indexOf(List<ImagePlus> list, ImagePlus imagePlus) {
        for (int i = 0; i < list.size(); ++i) {
            ImagePlus imagePlus2 = list.get(i);
            if (imagePlus2 != imagePlus && imagePlus2.getID() != imagePlus.getID()) continue;
            return i;
        }
        return 0;
    }

    private void updateFooter() {
        if (this.image == null) {
            this.footerLabel.setText("C1 Z1 T1");
        } else {
            String string = String.format("C%d/%d   Z%d/%d   T%d/%d", this.controls.channel(), this.image.getNChannels(), this.controls.slice(), this.image.getNSlices(), this.controls.frame(), this.image.getNFrames());
            if (this.seriesImages.length > 1) {
                string = string + String.format("   S%d/%d", this.controls.series(), this.seriesImages.length);
            }
            this.footerLabel.setText(string);
        }
    }

    private final class PreviewCanvas
    extends JPanel {
        private int cachedImageId = -1;
        private int cachedC = -1;
        private int cachedZ = -1;
        private int cachedT = -1;
        private BufferedImage cached;
        private volatile long generation;
        private long pending=-1;
        private double zoom = 1.0;
        private double panX;
        private double panY;
        private Point dragStart;
        private double dragPanX;
        private double dragPanY;

        PreviewCanvas() {
            this.setBackground(Color.BLACK);
            this.setToolTipText("Mouse wheel: zoom. Drag: pan. Fit: reset view.");
            this.setCursor(Cursor.getPredefinedCursor(12));
            MouseAdapter mouseAdapter = new MouseAdapter(){

                @Override
                public void mousePressed(MouseEvent mouseEvent) {
                    if(!analysisEnabled||!controlsEnabled)return;
                    PreviewCanvas.this.dragStart = mouseEvent.getPoint();
                    PreviewCanvas.this.dragPanX = PreviewCanvas.this.panX;
                    PreviewCanvas.this.dragPanY = PreviewCanvas.this.panY;
                    PreviewCanvas.this.setCursor(Cursor.getPredefinedCursor(13));
                }

                @Override
                public void mouseDragged(MouseEvent mouseEvent) {
                    if(!analysisEnabled||!controlsEnabled)return;
                    if (PreviewCanvas.this.dragStart == null) {
                        return;
                    }
                    PreviewCanvas.this.panX = PreviewCanvas.this.dragPanX + (double)mouseEvent.getX() - (double)((PreviewCanvas)PreviewCanvas.this).dragStart.x;
                    PreviewCanvas.this.panY = PreviewCanvas.this.dragPanY + (double)mouseEvent.getY() - (double)((PreviewCanvas)PreviewCanvas.this).dragStart.y;
                    PreviewCanvas.this.repaint();
                }

                @Override
                public void mouseReleased(MouseEvent mouseEvent) {
                    PreviewCanvas.this.dragStart = null;
                    PreviewCanvas.this.setCursor(Cursor.getPredefinedCursor(12));
                }

                @Override
                public void mouseWheelMoved(MouseWheelEvent mouseWheelEvent) {
                    if(!analysisEnabled||!controlsEnabled)return;
                    PreviewCanvas.this.changeZoom(mouseWheelEvent.getWheelRotation() < 0 ? 1.25 : 0.8);
                    mouseWheelEvent.consume();
                }
            };
            this.addMouseListener(mouseAdapter);
            this.addMouseMotionListener(mouseAdapter);
            this.addMouseWheelListener(mouseAdapter);
        }

        void invalidateCache() {
            generation++;
            this.cachedImageId = -1;
            this.cached = null;
            this.fitView();
            this.repaint();
        }

        void planeChanged() { generation++; repaint(); }

        void fitView() {
            this.zoom = 1.0;
            this.panX = 0.0;
            this.panY = 0.0;
            this.updateZoomLabel();
            this.repaint();
        }

        void changeZoom(double d) {
            double d2 = Math.max(1.0, Math.min(16.0, this.zoom * d));
            if (Math.abs(d2 - this.zoom) < 1.0E-9) {
                return;
            }
            this.zoom = d2;
            this.updateZoomLabel();
            this.repaint();
        }

        private void updateZoomLabel() {
            ImageSelectionPanel.this.zoomLabel.setText(String.format("%d%%", Math.round(this.zoom * 100.0)));
        }

        private BufferedImage previewImage() {
            if (ImageSelectionPanel.this.image == null) {
                return null;
            }
            int n = ImageSelectionPanel.this.controls.channel();
            int n2 = ImageSelectionPanel.this.controls.slice();
            int n3 = ImageSelectionPanel.this.controls.frame();
            if (this.cached != null && this.cachedImageId == ImageSelectionPanel.this.image.getID() && this.cachedC == n && this.cachedZ == n2 && this.cachedT == n3) {
                return this.cached;
            }
            final ImagePlus source=ImageSelectionPanel.this.image;
            final boolean mask=maskPreview;
            if(Boolean.getBoolean("filadh.layoutTest")) {
                cached=renderPlane(source,n,n2,n3,mask);cachedImageId=source.getID();cachedC=n;cachedZ=n2;cachedT=n3;return cached;
            }
            final long request=generation;
            if(pending!=request){
                pending=request;
                new javax.swing.SwingWorker<BufferedImage,Void>() {
                    protected BufferedImage doInBackground(){synchronized(source){return generation==request?renderPlane(source,n,n2,n3,mask):null;}}
                    protected void done(){try{BufferedImage rendered=get();if(!disposed&&generation==request&&image==source){cached=rendered;cachedImageId=source.getID();cachedC=n;cachedZ=n2;cachedT=n3;repaint();}}catch(Exception ignored){if(generation==request){cached=null;repaint();}}}
                }.execute();
            }
            return cached;
        }

        private BufferedImage renderPlane(ImagePlus source,int n,int n2,int n3,boolean mask) {
            int n4 = source.getStackIndex(n, n2, n3);
            ImageProcessor imageProcessor = source.getStack().getProcessor(n4).duplicate();
            if(mask&&imageProcessor.getBitDepth()!=24){imageProcessor.setThreshold(1,65535,ImageProcessor.NO_LUT_UPDATE);imageProcessor=imageProcessor.createMask();}
            else if (imageProcessor.getBitDepth() != 24) {
                imageProcessor.setColorModel((ColorModel)imageProcessor.getDefaultColorModel());
                double[] dArray = this.enhancedDisplayRange(imageProcessor);
                imageProcessor.setMinAndMax(dArray[0], dArray[1]);
            }
            return imageProcessor.getBufferedImage();
        }

        private double[] enhancedDisplayRange(ImageProcessor imageProcessor) {
            int n;
            int n2;
            int n3 = imageProcessor.getWidth();
            int n4 = imageProcessor.getHeight();
            long l = (long)n3 * (long)n4;
            int n5 = Math.max(1, (int)Math.ceil(Math.sqrt((double)l / 65536.0)));
            int n6 = Math.max(1, (n3 + n5 - 1) / n5 * ((n4 + n5 - 1) / n5));
            float[] fArray = new float[n6];
            int n7 = 0;
            float f = Float.POSITIVE_INFINITY;
            float f2 = Float.NEGATIVE_INFINITY;
            for (n2 = 0; n2 < n4; n2 += n5) {
                for (n = 0; n < n3; n += n5) {
                    float f3 = imageProcessor.getf(n, n2);
                    if (!Float.isFinite(f3)) continue;
                    fArray[n7++] = f3;
                    f = Math.min(f, f3);
                    f2 = Math.max(f2, f3);
                }
            }
            if (n7 == 0 || !(f2 > f)) {
                imageProcessor.resetMinAndMax();
                return new double[]{imageProcessor.getMin(), imageProcessor.getMax()};
            }
            Arrays.sort(fArray, 0, n7);
            n2 = this.percentileIndex(n7, 0.005);
            n = this.percentileIndex(n7, 0.995);
            double d = fArray[n2];
            double d2 = fArray[n];
            if (!(d2 > d)) {
                d = f;
                d2 = f2;
            }
            if (!(d2 > d)) {
                d2 = d + 1.0;
            }
            return new double[]{d, d2};
        }

        private int percentileIndex(int n, double d) {
            int n2 = (int)Math.floor((double)(n - 1) * d);
            return Math.max(0, Math.min(n - 1, n2));
        }

        /*
         * WARNING - Removed try catching itself - possible behaviour change.
         */
        @Override
        protected void paintComponent(Graphics graphics) {
            BufferedImage bufferedImage;
            super.paintComponent(graphics);
            try {
                bufferedImage = this.previewImage();
            }
            catch (RuntimeException runtimeException) {
                graphics.setColor(Color.LIGHT_GRAY);
                String string = "Preview unavailable";
                int n = Math.max(8, (this.getWidth() - graphics.getFontMetrics().stringWidth(string)) / 2);
                graphics.drawString(string, n, Math.max(20, this.getHeight() / 2));
                return;
            }
            if (bufferedImage == null) {
                graphics.setColor(Color.LIGHT_GRAY);
                String message=!analysisEnabled?"Analysis off":image!=null?"Loading image…":"No image selected";
                centeredText(graphics,message,Math.max(24,getHeight()/2-28));
                if(image==null||!analysisEnabled)centeredText(graphics,analysisEnabled?"or drop an image / folder":"Switch ON above to enable.",Math.min(getHeight()-16,getHeight()/2+112));
                return;
            }
            double d = Math.min((double)this.getWidth() / (double)bufferedImage.getWidth(), (double)this.getHeight() / (double)bufferedImage.getHeight());
            double d2 = d * this.zoom;
            int n = Math.max(1, (int)Math.round((double)bufferedImage.getWidth() * d2));
            int n2 = Math.max(1, (int)Math.round((double)bufferedImage.getHeight() * d2));
            int n3 = (this.getWidth() - n) / 2 + (int)Math.round(this.panX);
            int n4 = (this.getHeight() - n2) / 2 + (int)Math.round(this.panY);
            Graphics2D graphics2D = (Graphics2D)graphics.create();
            try {
                graphics2D.setRenderingHint(RenderingHints.KEY_INTERPOLATION, this.zoom > 1.0 ? RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR : RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                graphics2D.drawImage(bufferedImage, n3, n4, n, n2, null);
                this.paintContrastBadge(graphics2D);
                if(image!=null&&(cachedImageId!=image.getID()||cachedC!=controls.channel()||cachedZ!=controls.slice()||cachedT!=controls.frame())){
                    graphics2D.setColor(new Color(0,0,0,200));graphics2D.fillRoundRect(8,getHeight()-34,125,26,6,6);
                    graphics2D.setColor(Color.WHITE);graphics2D.drawString("Loading plane…",16,getHeight()-15);
                }
                if(!analysisEnabled){graphics2D.setColor(new Color(0,0,0,190));graphics2D.fillRect(0,0,getWidth(),getHeight());graphics2D.setColor(Color.WHITE);centeredText(graphics2D,"Analysis off",getHeight()/2);centeredText(graphics2D,"Switch ON above to include it.",getHeight()/2+30);}
            }
            finally {
                graphics2D.dispose();
            }
        }

        private void centeredText(Graphics g,String text,int y){g.drawString(text,Math.max(8,(getWidth()-g.getFontMetrics().stringWidth(text))/2),y);}
        private void paintContrastBadge(Graphics2D graphics2D) {
            if (ImageSelectionPanel.this.image == null || ImageSelectionPanel.this.image.getBitDepth() == 24) {
                return;
            }
            FontMetrics fontMetrics = graphics2D.getFontMetrics();
            int n = 6;
            int n2 = 3;
            int n3 = fontMetrics.stringWidth(maskPreview?"Mask preview":ImageSelectionPanel.CONTRAST_BADGE) + 2 * n;
            int n4 = fontMetrics.getHeight() + 2 * n2;
            int n5 = 8;
            int n6 = 8;
            Composite composite = graphics2D.getComposite();
            graphics2D.setComposite(AlphaComposite.SrcOver.derive(0.78f));
            graphics2D.setColor(Color.BLACK);
            graphics2D.fillRoundRect(n5, n6, n3, n4, 10, 10);
            graphics2D.setComposite(composite);
            graphics2D.setColor(new Color(255, 220, 90));
            graphics2D.drawString(maskPreview?"Mask preview":ImageSelectionPanel.CONTRAST_BADGE, n5 + n, n6 + n2 + fontMetrics.getAscent());
        }
    }

    private final class PlaneControls
    extends JPanel {
        private final JScrollBar s;
        private final JScrollBar c;
        private final JScrollBar z;
        private final JScrollBar t;
        private final JLabel sValue;
        private final JLabel cValue;
        private boolean channelAssigned;
        private boolean channelRequired=true;
        private boolean assigning;
        private final JLabel zValue;
        private final JLabel tValue;
        private final JPanel sRow;
        private boolean configuring;

        PlaneControls() {
            super(new GridLayout(0, 1, 0, 0));
            this.s = this.bar("File position");
            this.c = this.bar("Input channel");
            this.z = this.bar("Z slice");
            this.t = this.bar("Time frame");
            this.sValue = this.valueLabel();
            this.cValue = this.valueLabel();
            this.zValue = this.valueLabel();
            this.tValue = this.valueLabel();
            this.setPreferredSize(new Dimension(10, 77));
            this.setBorder(BorderFactory.createEmptyBorder(1, 4, 1, 4));
            this.add(this.row("C",this.c,this.cValue));
            java.awt.event.MouseAdapter confirmChannel=new java.awt.event.MouseAdapter(){
                public void mousePressed(java.awt.event.MouseEvent event){
                    if(c.isEnabled()&&javax.swing.SwingUtilities.isLeftMouseButton(event))assign(c.getValue());
                }
            };
            this.c.addMouseListener(confirmChannel);
            for(Component child:this.c.getComponents())child.addMouseListener(confirmChannel);
            this.c.addKeyListener(new java.awt.event.KeyAdapter(){
                public void keyPressed(java.awt.event.KeyEvent event){
                    int key=event.getKeyCode();
                    if(c.isEnabled()&&(key==java.awt.event.KeyEvent.VK_LEFT||key==java.awt.event.KeyEvent.VK_RIGHT||key==java.awt.event.KeyEvent.VK_UP||key==java.awt.event.KeyEvent.VK_DOWN||key==java.awt.event.KeyEvent.VK_HOME||key==java.awt.event.KeyEvent.VK_END||key==java.awt.event.KeyEvent.VK_PAGE_UP||key==java.awt.event.KeyEvent.VK_PAGE_DOWN||key==java.awt.event.KeyEvent.VK_SPACE))assign(c.getValue());
                }
            });
            this.add(this.row("Z", this.z, this.zValue));
            this.add(this.row("T", this.t, this.tValue));
            this.sRow = this.row("S", this.s, this.sValue);
            this.add(this.sRow);
            this.s.addAdjustmentListener(event -> this.seriesChanged());
            this.c.addAdjustmentListener(event -> this.channelChanged());
            this.z.addAdjustmentListener(event -> this.changed(this.z, this.zValue));
            this.t.addAdjustmentListener(event -> this.changed(this.t, this.tValue));
        }

        private JScrollBar bar(String name) {
            JScrollBar bar=new JScrollBar(JScrollBar.HORIZONTAL,1,1,1,2);
            bar.setPreferredSize(new Dimension(140,16));bar.setMinimumSize(new Dimension(48,16));
            bar.setBorder(BorderFactory.createLineBorder(new Color(140,150,160)));
            bar.setUI(new javax.swing.plaf.basic.BasicScrollBarUI(){
                protected void configureScrollBarColors(){thumbColor=new Color(86,132,177);thumbDarkShadowColor=new Color(55,92,130);thumbHighlightColor=new Color(145,180,210);thumbLightShadowColor=new Color(110,155,195);trackColor=new Color(220,225,230);trackHighlightColor=new Color(180,195,210);}
            });
            bar.setUnitIncrement(1);bar.setBlockIncrement(1);
            bar.getAccessibleContext().setAccessibleName(name);
            bar.setToolTipText(name+": drag the bar or use the end arrows. Keyboard arrows move one position.");
            return bar;
        }

        private JLabel valueLabel() {
            JLabel jLabel = new JLabel("1/1", 4);
            jLabel.setPreferredSize(new Dimension(62, 25));
            return jLabel;
        }

        private JPanel row(String string, Component jScrollBar, JLabel jLabel) {
            JPanel jPanel = new JPanel(new BorderLayout(4, 0));
            jPanel.setBorder(BorderFactory.createEmptyBorder(0, 1, 0, 1));
            JLabel jLabel2 = new JLabel(string, 0);
            jLabel2.setPreferredSize(new Dimension(26, 25));
            jPanel.add((Component)jLabel2, "West");
            JPanel track=new JPanel(new java.awt.GridBagLayout());
            java.awt.GridBagConstraints g=new java.awt.GridBagConstraints();g.weightx=1;g.fill=java.awt.GridBagConstraints.HORIZONTAL;track.add(jScrollBar,g);
            jPanel.add(track,"Center");
            jPanel.add((Component)jLabel, "East");
            return jPanel;
        }

        void configure(int n, int n2, int n3, boolean bl) {
            this.configuring=true;
            try {
                int channels=Math.max(1,n);
                this.c.setValues(Math.min(channels,this.c.getValue()),1,1,channels+1);
                this.c.setEnabled(true);
                updateChannelLabel();
                this.configure(this.z, this.zValue, n2, bl);
                this.configure(this.t, this.tValue, n3, bl);
            } finally {this.configuring=false;}
        }

        /*
         * WARNING - Removed try catching itself - possible behaviour change.
         */
        void configureSeries(int n, int n2) {
            this.configuring = true;
            try {
                int n3 = Math.max(1, n);
                int n4 = Math.max(1, Math.min(n3, n2));
                this.s.setValues(n4,1,1,n3+1);
                this.s.setEnabled(n3 > 1);
                this.sValue.setText(n4 + "/" + n3);
                this.sRow.setVisible(n3 > 1);
                if(n3>1 && this.sRow.getParent()!=this)this.add(this.sRow);
                if(n3<=1 && this.sRow.getParent()==this)this.remove(this.sRow);
                this.setPreferredSize(new Dimension(10, n3>1?102:77));
                this.revalidate();
                ImageSelectionPanel.this.revalidate();
                ImageSelectionPanel.this.repaint();
            }
            finally {
                this.configuring = false;
            }
        }

        /*
         * WARNING - Removed try catching itself - possible behaviour change.
         */
        void setSeries(int n) {
            this.configuring = true;
            try {
                int n2 = Math.max(1, this.s.getMaximum()-this.s.getVisibleAmount());
                int n3 = Math.max(1, Math.min(n2, n));
                this.s.setValue(n3);
                this.sValue.setText(n3 + "/" + n2);
            }
            finally {
                this.configuring = false;
            }
        }

        private void seriesChanged() {
            int n = Math.max(1, this.s.getMaximum()-this.s.getVisibleAmount());
            this.sValue.setText(this.s.getValue() + "/" + n);
            if (!this.configuring) {
                ImageSelectionPanel.this.selectSeries(this.s.getValue());
            }
        }

        private void configure(JScrollBar jScrollBar, JLabel jLabel, int n, boolean bl) {
            n = Math.max(1, n);
            int n2 = bl ? 1 : Math.max(1, Math.min(n, jScrollBar.getValue()));
            jScrollBar.setValues(n2,1,1,n+1);
            jScrollBar.setEnabled(n > 1);
            jLabel.setText(n2 + "/" + n);
        }

        void clearAssignment(){channelAssigned=false;updateChannelLabel();}
        void assignVisible(){channelAssigned=true;updateChannelLabel();}
        void assign(int channel){
            if(channel<1||channel>c.getMaximum()-c.getVisibleAmount())throw new IllegalArgumentException("Channel outside image dimensions: "+channel);
            assigning=true;
            try{c.setValue(channel);channelAssigned=true;updateChannelLabel();}finally{assigning=false;}
            ImageSelectionPanel.this.selectionChangedListener.run();
        }
        private void updateChannelLabel(){
            cValue.setText(Integer.toString(c.getValue())+"/"+(c.getMaximum()-c.getVisibleAmount()));
            String hint=channelAssigned?"Channel "+c.getValue()+" of "+(c.getMaximum()-c.getVisibleAmount())+" will be used. Drag the bar or use the end arrows to change it.":"No image loaded.";
            c.setToolTipText(hint);cValue.setToolTipText(hint);
            c.getAccessibleContext().setAccessibleDescription(hint);
        }
        private void channelChanged(){
            if(!configuring&&!assigning)channelAssigned=true;
            updateChannelLabel();
            ImageSelectionPanel.this.preview.planeChanged();
            ImageSelectionPanel.this.updateFooter();
            if(!configuring&&!assigning)ImageSelectionPanel.this.selectionChangedListener.run();
        }
        private void changed(JScrollBar jScrollBar, JLabel jLabel) {
            int n = Math.max(1, jScrollBar.getMaximum()-jScrollBar.getVisibleAmount());
            jLabel.setText(jScrollBar.getValue() + "/" + n);
            ImageSelectionPanel.this.preview.planeChanged();
            ImageSelectionPanel.this.updateFooter();
            if(!this.configuring)ImageSelectionPanel.this.selectionChangedListener.run();
        }

        int series() {
            return Math.max(1, this.s.getValue());
        }

        int channel() {
            return Math.max(1, this.c.getValue());
        }

        int slice() {
            return Math.max(1, this.z.getValue());
        }

        int frame() {
            return Math.max(1, this.t.getValue());
        }
    }
}


