package org.filadh.fiji.ui;

import ij.ImagePlus;
import java.awt.*;
import javax.swing.*;
import org.filadh.fiji.domain.PipelineSettings;
import org.filadh.fiji.results.PhysicalCalibration;

/** Each custom value has its own switch; pixel calibration is tied to one input/series. */
public final class ParametersPanel extends JPanel {
    private final PipelineSettings previous,defaults=new PipelineSettings();
    private final JCheckBox rescale,pixels;
    private final JCheckBox showReview;
    private final AxisSelection z,t,series;
    private final JSpinner target,x,y,fa,sf,area,length;
    private final JCheckBox customFa,customSf,customArea,customLength;
    private final JTextField outputPath=new JTextField();
    private final JComboBox<String> imageScope=new JComboBox<String>();
    private final JLabel individualSummary=new JLabel();
    private JPanel imageScopeRow;
    private int row,detectionRow;
    private String extraPixelKey;private JCheckBox extraPixels;private JSpinner extraX,extraY;
    public ParametersPanel(PipelineSettings settings,boolean scale,double targetValue,boolean allZ,boolean allT,boolean allSeries,ImagePlus image,int position,double[] override) {
        this(settings,scale,targetValue,allZ,allT,allSeries,image,position,override,new org.filadh.fiji.v41.RunConfig(),position);
    }
    public ParametersPanel(PipelineSettings settings,boolean scale,double targetValue,boolean allZ,boolean allT,boolean allSeries,ImagePlus image,int position,double[] override,org.filadh.fiji.v41.RunConfig scope,int seriesCount) {
        this(settings,scale,targetValue,allZ,allT,allSeries,image,position,override,scope,seriesCount,null);
    }
    public ParametersPanel(PipelineSettings settings,boolean scale,double targetValue,boolean allZ,boolean allT,boolean allSeries,ImagePlus image,int position,double[] override,org.filadh.fiji.v41.RunConfig scope,int seriesCount,java.io.File output) {
        super(new GridBagLayout());previous=settings.copy();setBorder(BorderFactory.createEmptyBorder(8,8,8,8));
        heading("Results");JPanel destination=new JPanel(new BorderLayout(8,0));outputPath.setText(output==null?"":output.getAbsolutePath());outputPath.setColumns(30);JButton browse=new JButton("Browse...");destination.add(outputPath,BorderLayout.CENTER);destination.add(browse,BorderLayout.EAST);browse.addActionListener(e->{String path=new ij.io.DirectoryChooser("Save FilAdh results").getDirectory();if(path!=null)outputPath.setText(path);});
        GridBagConstraints outputCell=cell(0);outputCell.gridwidth=3;add(destination,outputCell);row++;
        outputPath.setToolTipText("Save results here. Leave blank to use FilAdh-results beside the source.");
        showReview=check("Show results for a single image",true);
        showReview.setToolTipText("A single image (including its Z/T stack) can open for review. Multiple independent images/positions always save in the background. Uncheck to suppress all new result windows.");
        heading("Process - 1-based indices, BOTH range limits are INCLUSIVE");
        z=new AxisSelection("Z slices",allZ,scope.z,scope.zFrom,scope.zTo,scope.zStep,image==null?1:image.getNSlices(),scope.zSelected);
        t=new AxisSelection("Time frames",allT,scope.t,scope.tFrom,scope.tTo,scope.tStep,image==null?1:image.getNFrames(),scope.tSelected);
        series=new AxisSelection("Positions / series",allSeries,position,scope.seriesFrom,scope.seriesTo,scope.seriesStep,seriesCount,scope.seriesSelected);
        for(AxisSelection axis:new AxisSelection[]{z,t,series}){GridBagConstraints g=cell(0);g.gridwidth=3;add(axis,g);row++;}
        JButton choose=new JButton("Choose individual slices, frames or positions...");choose.setToolTipText("Choose any combination of Z slices, time frames and positions using checkboxes.");choose.addActionListener(e->chooseIndividual());GridBagConstraints choice=cell(0);choice.gridwidth=3;add(choose,choice);row++;
        GridBagConstraints summary=cell(0);summary.gridwidth=3;add(individualSummary,summary);row++;for(AxisSelection axis:new AxisSelection[]{z,t,series})axis.mode.addActionListener(e->updateIndividualSummary());updateIndividualSummary();
        if(Boolean.TRUE.equals(z.getClientProperty("FilAdh.RangeAdjusted"))||Boolean.TRUE.equals(t.getClientProperty("FilAdh.RangeAdjusted"))||Boolean.TRUE.equals(series.getClientProperty("FilAdh.RangeAdjusted")))text("A previous range was adjusted to fit this input. Check First, Last and Step.");
        text("Current uses the viewer coordinate. Range bounds are inclusive; Step starts at First.");
        heading("Input pixel size - this image and position only");
        text(image==null?"Load an image to set its pixel size.":image.getTitle()+" - position "+position);
        double px=Double.NaN,py=Double.NaN;
        if(image!=null){try{ImagePlus metadata=new ImagePlus("Pixel metadata",image.getProcessor());metadata.setCalibration(image.getCalibration().copy());for(String k:new String[]{"Info","FilAdh.PixelWidthMicron","FilAdh.PixelHeightMicron","FilAdh.FullImageWidthMicron","FilAdh.FullImageHeightMicron"})if(image.getProperty(k)!=null)metadata.setProperty(k,image.getProperty(k));PhysicalCalibration cal=PhysicalCalibration.require(metadata);px=cal.pixelWidthMicron;py=cal.pixelHeightMicron;}catch(IllegalArgumentException ignored){}}
        text(Double.isFinite(px)?String.format(java.util.Locale.ROOT,"Metadata: %.6f x %.6f um/pixel",px,py):"No calibrated pixel size found in this image.");
        pixels=check("Set pixel width and height for this input only",override!=null);pixels.setEnabled(image!=null);
        x=number(override==null?(Double.isFinite(px)?px:1):override[0],.000001,100000, .001);y=number(override==null?(Double.isFinite(py)?py:1):override[1],.000001,100000,.001);
        field("Pixel width (um/pixel)",x,null);field("Pixel height (um/pixel)",y,null);
        pixels.addActionListener(e->{x.setEnabled(pixels.isSelected());y.setEnabled(pixels.isSelected());});x.setEnabled(pixels.isSelected());y.setEnabled(pixels.isSelected());
        text("Only pixel calibration changes. Other input files/positions keep their own metadata.");
        heading("Model sampling - this run");rescale=check("Downscale finer images before inference",scale);target=number(targetValue,.01,10,.001);field("Training pixel size (um/pixel)",target,null);
        text("Masks return to original dimensions. Coarser sampling may reduce accuracy.");
        detectionRow=row;heading("Detection - this run");text("Enable Custom beside a value to change that parameter only.");
        fa=number(settings.faThreshold,0,1,.01);sf=number(settings.sfThreshold,0,1,.001);area=number(settings.faMinimumAreaMicron2,.000001,100000,.01);length=number(settings.sfMinimumSkeletonLengthMicron,.000001,100000,.1);
        customFa=custom("FA probability threshold",fa,settings.faThreshold,defaults.faThreshold);customSf=custom("Filament probability threshold",sf,settings.sfThreshold,defaults.sfThreshold);
        customArea=custom("FA minimum area (um2)",area,settings.faMinimumAreaMicron2,defaults.faMinimumAreaMicron2);customLength=custom("Filament minimum length (um)",length,settings.sfMinimumSkeletonLengthMicron,defaults.sfMinimumSkeletonLengthMicron);
        org.filadh.fiji.FilAdhPlugin.largeFont(this);
    }
    public void setFileSelection(boolean collection,int count){
        if(imageScopeRow==null){
            GridBagLayout layout=(GridBagLayout)getLayout();for(Component child:getComponents()){GridBagConstraints g=layout.getConstraints(child);g.gridy++;layout.setConstraints(child,g);}row++;detectionRow++;
            imageScopeRow=new JPanel(new FlowLayout(FlowLayout.LEFT,8,0));imageScopeRow.add(new JLabel("Images to process"));imageScopeRow.add(imageScope);
            GridBagConstraints g=cell(0);g.gridy=0;g.gridwidth=3;add(imageScopeRow,g);
        }
        imageScope.removeAllItems();imageScope.addItem("Displayed image");imageScope.addItem("Loaded collection ("+Math.max(1,count)+" images)");imageScope.setSelectedIndex(collection?1:0);imageScope.setEnabled(count>1);
        imageScope.setToolTipText("Displayed image processes the file shown in the viewer. Loaded collection processes every selected file. Z, time and position choices below apply within those files.");
        org.filadh.fiji.FilAdhPlugin.largeFont(imageScopeRow);revalidate();
    }
    public void addPixelInput(String title,ImagePlus image,int position,double[] override,String key){
        extraPixelKey=key;heading(title+" - this image and position only");text(image.getTitle()+" - position "+position);double px=1,py=1;try{ImagePlus metadata=new ImagePlus("Metadata",image.getProcessor());metadata.setCalibration(image.getCalibration().copy());for(String property:new String[]{"Info","FilAdh.PixelWidthMicron","FilAdh.PixelHeightMicron","FilAdh.FullImageWidthMicron","FilAdh.FullImageHeightMicron"})if(image.getProperty(property)!=null)metadata.setProperty(property,image.getProperty(property));PhysicalCalibration cal=PhysicalCalibration.require(metadata);px=cal.pixelWidthMicron;py=cal.pixelHeightMicron;text(String.format(java.util.Locale.ROOT,"Metadata: %.6f x %.6f um/pixel",px,py));}catch(IllegalArgumentException e){text("No calibrated pixel size found for this input.");}
        extraPixels=check("Set pixel width and height for this actin input only",override!=null);extraX=number(override==null?px:override[0],.000001,100000,.001);extraY=number(override==null?py:override[1],.000001,100000,.001);field("Pixel width (um/pixel)",extraX,null);field("Pixel height (um/pixel)",extraY,null);extraX.setEnabled(extraPixels.isSelected());extraY.setEnabled(extraPixels.isSelected());extraPixels.addActionListener(e->{extraX.setEnabled(extraPixels.isSelected());extraY.setEnabled(extraPixels.isSelected());});org.filadh.fiji.FilAdhPlugin.largeFont(this);
    }
    public String additionalPixelKey(){return extraPixelKey;}
    public double[] additionalPixelSize(){return extraPixels!=null&&extraPixels.isSelected()?new double[]{value(extraX),value(extraY)}:null;}
    public boolean processCollection(){return imageScope.getSelectedIndex()==1;}
    public void forClassifier(){GridBagLayout layout=(GridBagLayout)getLayout();for(Component c:getComponents())if(layout.getConstraints(c).gridy>=detectionRow)remove(c);revalidate();}
    private GridBagConstraints cell(int col){GridBagConstraints g=new GridBagConstraints();g.gridx=col;g.gridy=row;g.anchor=GridBagConstraints.WEST;g.insets=new Insets(4,5,4,10);g.weightx=col==0?1:0;g.fill=col==0?GridBagConstraints.HORIZONTAL:GridBagConstraints.NONE;return g;}
    private void text(String s){GridBagConstraints g=cell(0);g.gridwidth=3;add(new JLabel(s),g);row++;}
    private void heading(String s){JLabel l=new JLabel(s);l.setFont(l.getFont().deriveFont(Font.BOLD,19f));GridBagConstraints g=cell(0);g.gridwidth=3;g.insets.top=row==0?2:18;add(l,g);row++;}
    private JCheckBox check(String s,boolean v){JCheckBox box=new JCheckBox(s,v);GridBagConstraints g=cell(0);g.gridwidth=3;add(box,g);row++;return box;}
    private static JSpinner number(double value,double min,double max,double step){JSpinner s=new JSpinner(new SpinnerNumberModel(value,min,max,step));JSpinner.NumberEditor e=new JSpinner.NumberEditor(s,"0.######");e.getTextField().setColumns(10);s.setEditor(e);s.setPreferredSize(new Dimension(180,34));return s;}
    private void field(String name,JSpinner s,JCheckBox box){add(new JLabel(name),cell(0));add(s,cell(1));if(box!=null)add(box,cell(2));row++;}
    private JCheckBox custom(String name,JSpinner s,double v,double defaultValue){JCheckBox box=new JCheckBox("Custom",v!=defaultValue);box.setToolTipText("Change only "+name+". Uncheck to use "+defaultValue+".");s.setEnabled(box.isSelected());box.addActionListener(e->s.setEnabled(box.isSelected()));field(name,s,box);return box;}
    public JScrollPane scrollPane(){JScrollPane scroll=new JScrollPane(this);UiLayout.styleScrollPane(scroll);Rectangle screen=GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();scroll.setPreferredSize(new Dimension(Math.min(1080,screen.width-120),Math.min(760,screen.height-180)));scroll.getVerticalScrollBar().setUnitIncrement(28);return scroll;}
    private static double value(JSpinner s){try{s.commitEdit();}catch(java.text.ParseException e){throw new IllegalArgumentException("Enter a valid number.");}return ((Number)s.getValue()).doubleValue();}
    public void setShowReview(boolean show){showReview.setSelected(show);}
    public boolean showReview(){return showReview.isSelected();}
    public java.io.File outputFolder(){return outputPath.getText().trim().isEmpty()?null:org.filadh.fiji.v41.RunConfig.path(outputPath.getText());}
    public void validateValues(){java.io.File dir=outputFolder();if(dir!=null&&dir.exists()&&!dir.isDirectory())throw new IllegalArgumentException("Results destination must be a folder.");z.validateRange();t.validateRange();series.validateRange();double v=target();if(!Double.isFinite(v)||v<.01||v>10)throw new IllegalArgumentException("Training pixel size must be between 0.01 and 10 um/pixel.");if(pixels.isSelected()&&(!Double.isFinite(value(x)+value(y))||value(x)<=0||value(y)<=0))throw new IllegalArgumentException("Pixel width and height must be positive.");double[] extra=additionalPixelSize();if(extra!=null&&(!Double.isFinite(extra[0]+extra[1])||extra[0]<=0||extra[1]<=0))throw new IllegalArgumentException("Actin pixel sizes must be positive.");settings();}
    public PipelineSettings settings(){PipelineSettings s=previous.copy();s.useManualPixelSize=false;s.faThreshold=customFa.isSelected()?value(fa):defaults.faThreshold;s.sfThreshold=customSf.isSelected()?value(sf):defaults.sfThreshold;s.faMinimumAreaMicron2=customArea.isSelected()?value(area):defaults.faMinimumAreaMicron2;s.sfMinimumSkeletonLengthMicron=customLength.isSelected()?value(length):defaults.sfMinimumSkeletonLengthMicron;if(!Double.isFinite(s.faThreshold+s.sfThreshold+s.faMinimumAreaMicron2+s.sfMinimumSkeletonLengthMicron)||s.faThreshold<0||s.faThreshold>1||s.sfThreshold<0||s.sfThreshold>1||s.faMinimumAreaMicron2<=0||s.sfMinimumSkeletonLengthMicron<=0)throw new IllegalArgumentException("Thresholds must be 0-1 and size filters must be positive.");return s;}
    public double[] pixelSize(){return pixels.isSelected()?new double[]{value(x),value(y)}:null;}
    public boolean rescale(){return rescale.isSelected();}public double target(){return value(target);}public boolean allZ(){return z.mode.getSelectedIndex()==1;}public boolean allT(){return t.mode.getSelectedIndex()==1;}public boolean allSeries(){return series.mode.getSelectedIndex()==1;}
    public void copyRangesTo(org.filadh.fiji.v41.RunConfig c){c.zFrom=z.first();c.zTo=z.last();c.zStep=z.stride();c.tFrom=t.first();c.tTo=t.last();c.tStep=t.stride();c.seriesFrom=series.first();c.seriesTo=series.last();c.seriesStep=series.stride();c.zSelected=z.selection();c.tSelected=t.selection();c.seriesSelected=series.selection();}
    private void updateIndividualSummary(){StringBuilder text=new StringBuilder();for(AxisSelection axis:new AxisSelection[]{z,t,series}){int[] selected=axis.selection();if(selected==null)continue;if(text.length()>0)text.append("   |   ");text.append(axis.axis).append(": ");for(int i=0;i<Math.min(12,selected.length);i++){if(i>0)text.append(", ");text.append(selected[i]);}if(selected.length>12)text.append(" ... (").append(selected.length).append(" selected)");}individualSummary.setText(text.toString());individualSummary.setVisible(text.length()>0);revalidate();}
    private void chooseIndividual(){
        AxisSelection[] axes={z,t,series};java.util.List<JCheckBox[]> boxes=new java.util.ArrayList<JCheckBox[]>();JPanel body=createChoicePanel(axes,boxes);
        JScrollPane scroll=new JScrollPane(body);UiLayout.styleScrollPane(scroll);scroll.setPreferredSize(new Dimension(760,340));
        scroll.getViewport().addComponentListener(new java.awt.event.ComponentAdapter(){public void componentResized(java.awt.event.ComponentEvent e){((ChoicePanel)body).reflow(scroll.getViewport().getWidth());}});
        while(true){JOptionPane pane=new JOptionPane(scroll,JOptionPane.PLAIN_MESSAGE,JOptionPane.OK_CANCEL_OPTION);JDialog dialog=createChoiceDialog(pane);dialog.setVisible(true);Object answer=pane.getValue();dialog.dispose();if(!(answer instanceof Integer)||((Integer)answer)!=JOptionPane.OK_OPTION)break;boolean valid=true;for(JCheckBox[] group:boxes){boolean any=false;for(JCheckBox item:group)any|=item.isSelected();valid&=any;}if(!valid){JOptionPane.showMessageDialog(this,"Choose at least one slice, frame and position.");continue;}for(int i=0;i<axes.length;i++){java.util.ArrayList<Integer> values=new java.util.ArrayList<Integer>();for(int j=0;j<boxes.get(i).length;j++)if(boxes.get(i)[j].isSelected())values.add(j+1);int[] selected=new int[values.size()];for(int j=0;j<selected.length;j++)selected[j]=values.get(j);axes[i].setChosen(selected);}updateIndividualSummary();break;}
    }
    private JDialog createChoiceDialog(JOptionPane pane){JDialog dialog=pane.createDialog(this,"Choose slices, frames and positions");org.filadh.fiji.FilAdhPlugin.largeFont(pane);dialog.pack();dialog.setResizable(true);dialog.setMinimumSize(new Dimension(480,300));dialog.setLocationRelativeTo(this);return dialog;}
    private static JPanel createChoicePanel(AxisSelection[] axes,java.util.List<JCheckBox[]> boxes){
        ChoicePanel body=new ChoicePanel();body.setLayout(new BoxLayout(body,BoxLayout.Y_AXIS));body.setBackground(new Color(250,251,253));body.setBorder(BorderFactory.createEmptyBorder(6,6,6,6));
        JLabel help=new JLabel("Choose at least one item per group.");help.setAlignmentX(Component.LEFT_ALIGNMENT);body.add(help);JLabel channelHint=new JLabel("Channels (C): choose them in each viewer.");channelHint.setAlignmentX(Component.LEFT_ALIGNMENT);body.add(channelHint);
        for(AxisSelection axis:axes){java.util.Set<Integer> chosen=new java.util.HashSet<Integer>();for(int n:axis.chosen())chosen.add(n);ChoiceGroup group=new ChoiceGroup(axis.axis,axis.maximum,chosen);boxes.add(group.items);group.setAlignmentX(Component.LEFT_ALIGNMENT);body.add(Box.createVerticalStrut(5));body.add(group);body.groups.add(group);}
        org.filadh.fiji.FilAdhPlugin.largeFont(body);return body;
    }
    private static final class ChoicePanel extends JPanel implements Scrollable {
        final java.util.List<ChoiceGroup> groups=new java.util.ArrayList<ChoiceGroup>();
        void reflow(int width){for(ChoiceGroup group:groups)group.reflow(width);revalidate();repaint();}
        public Dimension getPreferredScrollableViewportSize(){return new Dimension(760,340);}public int getScrollableUnitIncrement(Rectangle visible,int orientation,int direction){return 32;}public int getScrollableBlockIncrement(Rectangle visible,int orientation,int direction){return Math.max(32,visible.height-32);}public boolean getScrollableTracksViewportWidth(){return true;}public boolean getScrollableTracksViewportHeight(){return false;}
    }
    private static final class ChoiceGroup extends JPanel {
        final JCheckBox[] items;final JPanel grid=new JPanel();final JLabel count=new JLabel();final String axis;int columns=0;
        ChoiceGroup(String axis,int maximum,java.util.Set<Integer> chosen){super(new BorderLayout(4,2));this.axis=axis;setBackground(Color.WHITE);setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(new Color(185,196,207)),BorderFactory.createEmptyBorder(3,6,5,6)));
            JPanel header=new JPanel(new BorderLayout());header.setOpaque(false);header.add(count,BorderLayout.CENTER);JPanel buttons=new JPanel(new FlowLayout(FlowLayout.RIGHT,4,0));buttons.setOpaque(false);JButton all=new JButton("All"),clear=new JButton("Clear");all.setMargin(new Insets(1,8,1,8));clear.setMargin(new Insets(1,8,1,8));buttons.add(all);buttons.add(clear);header.add(buttons,BorderLayout.EAST);add(header,BorderLayout.NORTH);
            grid.setOpaque(false);items=new JCheckBox[maximum];for(int i=0;i<maximum;i++){JCheckBox item=new JCheckBox(Integer.toString(i+1),chosen.contains(i+1));item.setOpaque(true);item.setBorderPainted(true);item.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(new Color(181,196,209)),BorderFactory.createEmptyBorder(3,6,3,6)));item.setPreferredSize(new Dimension(76,36));items[i]=item;grid.add(item);item.addActionListener(e->refresh());}add(grid,BorderLayout.CENTER);all.addActionListener(e->{for(JCheckBox item:items)item.setSelected(true);refresh();});clear.addActionListener(e->{for(JCheckBox item:items)item.setSelected(false);refresh();});reflow(740);refresh();
        }
        void reflow(int width){int next=Math.max(1,(width-32)/90);if(next!=columns){columns=next;grid.setLayout(new GridLayout(0,columns,5,4));grid.revalidate();revalidate();}}
        void refresh(){int n=0;for(JCheckBox item:items){if(item.isSelected())n++;item.setBackground(item.isSelected()?new Color(213,236,252):Color.WHITE);item.setForeground(new Color(30,45,58));}count.setText(axis+"  "+n+" / "+items.length);repaint();}
        public Dimension getMaximumSize(){Dimension size=getPreferredSize();return new Dimension(Integer.MAX_VALUE,size.height);}
    }
    public static final class AxisSelection extends JPanel {
        final JComboBox<String> mode=new JComboBox<String>(new String[]{"Current","All","Range"});
        final JSpinner from,to,step;final int maximum,current;final String axis;int[] custom;
        private boolean adjusting;
        AxisSelection(String axis,boolean all,int current,int first,int last,int stride,int maximum,int[] selected){super(new FlowLayout(FlowLayout.LEFT,8,0));this.axis=axis;this.maximum=Math.max(1,maximum);this.current=clamp(current);this.custom=selected==null?null:selected.clone();boolean adjusted=false;
            if(custom!=null){java.util.TreeSet<Integer> valid=new java.util.TreeSet<Integer>();for(int n:custom)if(n>=1&&n<=this.maximum)valid.add(n);adjusted=valid.size()!=custom.length;custom=valid.isEmpty()?null:valid.stream().mapToInt(Integer::intValue).toArray();}
            JLabel label=new JLabel(axis+" (1.."+this.maximum+")");label.setPreferredSize(new Dimension(Math.max(245,label.getPreferredSize().width+8),32));add(label);mode.setPreferredSize(new Dimension(125,34));add(mode);
            int start=clamp(first>0?first:all?1:current),end=Math.max(start,clamp(last>0?last:all?this.maximum:current));
            from=index(start,this.maximum);to=index(end,this.maximum);step=index(Math.max(1,Math.min(stride,end-start+1)),end-start+1);
            add(new JLabel("First"));add(from);add(new JLabel("Last"));add(to);add(new JLabel("Step"));add(step);
            from.addChangeListener(e->ordered(true));to.addChangeListener(e->ordered(false));
            if(custom!=null)setRange(custom[0],custom[custom.length-1]);
            if(this.maximum>1&&custom!=null)mode.getModel().setSelectedItem("Selected");else mode.setSelectedIndex(this.maximum==1?0:first>0?2:all?1:0);mode.setEnabled(maximum>1);mode.addActionListener(e->{if(mode.getSelectedIndex()==1||mode.getSelectedIndex()==2)setRange(1,this.maximum);else if(mode.getSelectedIndex()==0)setRange(this.current,this.current);enabledFields();});enabledFields();
            setToolTipText("Inclusive bounds: 1.."+this.maximum+". Step starts at First; Last is included when reached by the step.");
            if(adjusted||first>this.maximum||last>this.maximum||first>last&&first>0||stride>end-start+1){putClientProperty("FilAdh.RangeAdjusted",Boolean.TRUE);label.setForeground(new Color(145,75,0));}
        }
        private int clamp(int value){return Math.max(1,Math.min(maximum,value));}
        private static JSpinner index(int value,int maximum){JSpinner s=new JSpinner(new SpinnerNumberModel(value,1,Math.max(1,maximum),1));JSpinner.NumberEditor editor=new JSpinner.NumberEditor(s,"0");editor.getTextField().setColumns(4);editor.getTextField().setFocusLostBehavior(JFormattedTextField.COMMIT_OR_REVERT);s.setEditor(editor);s.setPreferredSize(new Dimension(82,34));return s;}
        private void setRange(int a,int b){adjusting=true;try{from.setValue(a);to.setValue(b);step.setValue(1);((SpinnerNumberModel)step.getModel()).setMaximum(b-a+1);}finally{adjusting=false;}}
        private int[] allIndices(){int[] values=new int[maximum];for(int i=0;i<maximum;i++)values[i]=i+1;return values;}
        int[] chosen(){int m=mode.getSelectedIndex();if(m<0&&custom!=null)return custom.clone();if(m==1)return allIndices();if(m==0)return new int[]{current};java.util.ArrayList<Integer> out=new java.util.ArrayList<Integer>();for(int i=first();i<=last();i+=stride())out.add(i);int[] result=new int[out.size()];for(int i=0;i<result.length;i++)result[i]=out.get(i);return result;}
        void setChosen(int[] values){custom=values.clone();if(values.length==maximum){mode.setSelectedIndex(1);setRange(1,maximum);}else if(values.length==1&&values[0]==current){mode.setSelectedIndex(0);setRange(current,current);}else{mode.getModel().setSelectedItem("Selected");setRange(values[0],values[values.length-1]);}enabledFields();}
        int[] selection(){return mode.getSelectedIndex()<0&&custom!=null?custom.clone():null;}
        private void ordered(boolean firstChanged){if(adjusting)return;adjusting=true;try{int a=clamp(((Number)from.getValue()).intValue()),b=clamp(((Number)to.getValue()).intValue());from.setValue(a);to.setValue(b);if(a>b){if(firstChanged)to.setValue(a);else from.setValue(b);}int span=((Number)to.getValue()).intValue()-((Number)from.getValue()).intValue()+1;SpinnerNumberModel model=(SpinnerNumberModel)step.getModel();if(((Number)step.getValue()).intValue()>span)step.setValue(span);model.setMaximum(span);}finally{adjusting=false;}}
        private void enabledFields(){boolean selected=maximum>1&&mode.getSelectedIndex()==2;from.setEnabled(selected);to.setEnabled(selected);step.setEnabled(selected);mode.setToolTipText(mode.getSelectedIndex()<0&&custom!=null?"Selected: "+java.util.Arrays.toString(custom):"Choose the current coordinate, all, a range or individual indices.");}
        int first(){return mode.getSelectedIndex()==2?(int)value(from):0;}int last(){return mode.getSelectedIndex()==2?(int)value(to):0;}int stride(){return mode.getSelectedIndex()==2?(int)value(step):1;}
        void validateRange(){if(mode.getSelectedIndex()==2){int a=first(),b=last(),n=stride();if(a<1||b<a||b>maximum||n<1||n>b-a+1)throw new IllegalArgumentException(axis+": choose First <= Last within 1.."+maximum+" and Step <= the range length. Both limits are inclusive.");}if(mode.getSelectedIndex()<0){if(custom==null||custom.length==0)throw new IllegalArgumentException(axis+": choose at least one index.");int prev=0;for(int n:custom){if(n<=prev||n>maximum)throw new IllegalArgumentException(axis+": selected indices must be within 1.."+maximum+"; review the individual selection.");prev=n;}}}

    }
}
