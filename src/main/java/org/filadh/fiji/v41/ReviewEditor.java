package org.filadh.fiji.v41;

import ij.*;
import ij.gui.*;
import ij.plugin.frame.RoiManager;
import java.awt.*;
import java.awt.event.*;
import java.util.*;
import java.util.List;
import javax.swing.*;

/** Read-only visual picking plus explicit, reversible edits of canonical segmentation. */
public final class ReviewEditor {
    private final ReviewSession session;
    private final Set<String> selected=new LinkedHashSet<String>();
    private final Deque<Edit> undo=new ArrayDeque<Edit>(),redo=new ArrayDeque<Edit>();
    private final Map<ImageCanvas,MouseAdapter> listeners=new IdentityHashMap<ImageCanvas,MouseAdapter>();
    private static final Map<ImagePlus,ReviewEditor> editors=new IdentityHashMap<ImagePlus,ReviewEditor>();
    private static boolean keyboardInstalled;
    private static final KeyEventDispatcher KEYBOARD=ReviewEditor::dispatchKey;
    private boolean selecting;
    private long historyBytes;
    public ReviewEditor(ReviewSession session){this.session=session;}
    public boolean canUndo(){return !undo.isEmpty();}
    public boolean canRedo(){return !redo.isEmpty();}
    private interface Edit {void undo();void redo();long bytes();String name();}
    private static final class Removal implements Edit {
        final Map<PlaneResult,List<String>> objects;
        final Map<PlaneResult,PlaneResult.Snapshot> before=new LinkedHashMap<PlaneResult,PlaneResult.Snapshot>();
        Removal(Map<PlaneResult,List<String>> objects){this.objects=objects;for(PlaneResult p:objects.keySet())before.put(p,p.snapshot());}
        public void undo(){for(PlaneResult p:before.keySet())before.get(p).restore(p);}
        public void redo(){for(PlaneResult p:objects.keySet())p.removeAll(objects.get(p));}
        public long bytes(){long n=0;for(PlaneResult.Snapshot s:before.values())n+=s.bytes;return n;}
        public String name(){return "delete objects";}
    }
    private void record(Edit edit){redo.clear();undo.addLast(edit);historyBytes+=edit.bytes();while(undo.size()>1&&(undo.size()>30||historyBytes>128L*1024*1024))historyBytes-=undo.removeFirst().bytes();}
    public void remove(Map<PlaneResult,List<String>> objects){synchronized(session){if(!session.allowDeletion||objects.isEmpty())return;Removal edit=new Removal(objects);edit.redo();record(edit);selected.clear();session.changed("Deleted objects - Ctrl+Z to undo");}}
    public void changeClass(final PlaneResult p,final int id,final int cls){synchronized(session){final int previous=p.classes[id];if(previous==cls)return;Edit edit=new Edit(){public void undo(){p.changeClass(id,previous);}public void redo(){p.changeClass(id,cls);}public long bytes(){return 64;}public String name(){return "class change";}};edit.redo();record(edit);session.changed("Class corrected - Ctrl+Z to undo");}}
    public boolean undo(){synchronized(session){if(undo.isEmpty()){session.reviewStatus("No correction to undo in this session.");return false;}Edit e=undo.removeLast();historyBytes-=e.bytes();e.undo();redo.addLast(e);selected.clear();session.changed("Undid "+e.name());return true;}}
    public boolean redo(){synchronized(session){if(redo.isEmpty())return false;Edit e=redo.removeLast();e.redo();undo.addLast(e);historyBytes+=e.bytes();selected.clear();session.changed("Redid "+e.name());return true;}}
    public void install(final ImagePlus image){
        if(image==null)return;editors.put(image,this);
        if(!keyboardInstalled){KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(KEYBOARD);keyboardInstalled=true;}
        final ImageCanvas canvas=image.getCanvas();if(canvas==null||listeners.containsKey(canvas))return;
        MouseAdapter listener=new MouseAdapter(){int px,py;
            public void mousePressed(MouseEvent e){px=e.getX();py=e.getY();}
            public void mouseReleased(MouseEvent e){int tool=Toolbar.getToolId();if(tool!=Toolbar.RECTANGLE&&tool!=Toolbar.OVAL&&tool!=Toolbar.POINT)return;if(e.getButton()!=MouseEvent.BUTTON1||e.isAltDown()||e.isControlDown()||e.isShiftDown()||Math.abs(px-e.getX())+Math.abs(py-e.getY())>4)return;
                int x=canvas.offScreenX(e.getX()),y=canvas.offScreenY(e.getY());SwingUtilities.invokeLater(()->pick(image,x,y));}
        };
        listeners.put(canvas,listener);canvas.addMouseListener(listener);
    }
    public void dispose(){for(ImageCanvas c:listeners.keySet())c.removeMouseListener(listeners.get(c));listeners.clear();for(Iterator<Map.Entry<ImagePlus,ReviewEditor>> it=editors.entrySet().iterator();it.hasNext();)if(it.next().getValue()==this)it.remove();undo.clear();redo.clear();selected.clear();historyBytes=0;if(editors.isEmpty()&&keyboardInstalled){KeyboardFocusManager.getCurrentKeyboardFocusManager().removeKeyEventDispatcher(KEYBOARD);keyboardInstalled=false;}}
    public static boolean dispatchKey(KeyEvent e){
        if(e.getID()!=KeyEvent.KEY_PRESSED)return false;
        if(e.getComponent() instanceof javax.swing.text.JTextComponent||e.getComponent() instanceof java.awt.TextComponent)return false;
        ImagePlus image=null;Component c=e.getComponent();for(Component a=c;a!=null;a=a.getParent()){if(a instanceof ImageCanvas){image=((ImageCanvas)a).getImage();break;}if(a instanceof ImageWindow){image=((ImageWindow)a).getImagePlus();break;}}
        ReviewEditor editor=editors.get(image);if(editor==null)editor=ReviewSession.editorForComponent(c);if(editor==null)return false;
        if((e.isControlDown()||e.isMetaDown())&&e.getKeyCode()==KeyEvent.VK_Z){if(e.isShiftDown())editor.redo();else{ReviewSession.synchronizeNow();editor.undo();}e.consume();return true;}
        if((e.isControlDown()||e.isMetaDown())&&e.getKeyCode()==KeyEvent.VK_Y){editor.redo();e.consume();return true;}
        if((e.getKeyCode()==KeyEvent.VK_DELETE||e.getKeyCode()==KeyEvent.VK_BACK_SPACE)&&(!editor.session.allowDeletion||image!=null)){if(editor.session.allowDeletion)editor.deleteFromImage(image);e.consume();return true;}
        return false;
    }
    private PlaneResult planeFor(ImagePlus image){PlaneResult viewer=session.viewerPlane(image);if(viewer!=null)return viewer;for(PlaneResult p:session.planes)if(image==p.faLabels||image==p.sfLabels||image==p.classImage||image==session.source&&p.z==image.getZ()&&p.t==image.getT())return p;return null;}
    private static int at(int[] pixels,int w,int h,int x,int y){if(pixels==null||x<0||y<0||x>=w||y>=h)return 0;return pixels[y*w+x];}
    private static int hit(int[] labels,int w,int h,int x,int y){int id=at(labels,w,h,x,y);if(id>0)return id;double nearest=10;int found=0;for(int dy=-3;dy<=3;dy++)for(int dx=-3;dx<=3;dx++){double d=dx*dx+dy*dy;if(d>=nearest)continue;id=at(labels,w,h,x+dx,y+dy);if(id>0){nearest=d;found=id;}}return found;}
    public boolean pick(ImagePlus image,int x,int y){synchronized(session){PlaneResult p=planeFor(image);if(p==null||p.placeholder&&(image==p.classImage||session.isClassViewer(image)))return false;boolean focal=image==p.faLabels||session.isFaViewer(image)||image==session.source&&image.getC()==p.faChannel&&p.faChannel!=p.sfChannel;int[] labels=focal?p.fa:p.sf;
        if(image==session.source&&image.getC()!=p.faChannel&&image.getC()!=p.sfChannel)return false;
        int id=hit(labels,p.width,p.height,x,y);
        if(id==0&&(image==p.classImage||session.isClassViewer(image)||image==session.source&&p.faChannel==p.sfChannel)){id=hit(p.fa,p.width,p.height,x,y);focal=true;}
        if(id==0)return false;for(String key:p.rois.keySet())if(p.faNames.contains(key)==focal&&p.ids.get(key)==id){image.deleteRoi();select(p,key,false);return true;}return false;
    }}
    public void select(PlaneResult p,String key,boolean bringSource){synchronized(session){if(selecting||!p.rois.containsKey(key))return;selecting=true;
        try{selected.clear();selected.add(key);boolean focal=p.faNames.contains(key);int channel=focal&&p.faChannel>0?p.faChannel:p.sfChannel;session.source.setPosition(channel,p.z,p.t);if(session.source.getRoi()!=null&&session.source.getRoi().getProperty("FilAdh.ID")!=null)session.source.deleteRoi();
            session.selectClassRow(p,focal?-1:p.ids.get(key));session.repaintSelection();session.restoreManagerSelection();session.reviewStatus(p.objectName(key)+" - highlighted in white");
            if(bringSource&&session.source.getWindow()!=null)session.source.getWindow().toFront();
        }finally{selecting=false;}
    }}
    public void followManager(RoiManager manager){if(selecting||manager==null)return;Set<String> next=new LinkedHashSet<String>();Roi[] entries=manager.getRoisAsArray();for(int i:manager.getSelectedIndexes()){Roi r=entries[i];String k=r.getProperty("FilAdh.ID");for(PlaneResult p:session.planes)if(p.rois.containsKey(k))next.add(k);}
        if(next.equals(selected))return;if(next.size()==1){String key=next.iterator().next();for(PlaneResult p:session.planes)if(p.rois.containsKey(key)){select(p,key,false);return;}}
        synchronized(session){selected.clear();selected.addAll(next);session.repaintSelection();}
    }
    public Set<String> selectedKeys(){return new LinkedHashSet<String>(selected);}
    public void restoreTableSelection(){if(selected.size()!=1)return;String key=selected.iterator().next();for(PlaneResult p:session.planes)if(p.rois.containsKey(key))session.selectClassRow(p,p.faNames.contains(key)?-1:p.ids.get(key));}
    public Overlay decorate(Overlay base,ImagePlus image){Overlay overlay=new Overlay();if(base!=null)for(Roi r:base)if(r.getProperty("FilAdh.Highlight")==null)overlay.add((Roi)r.clone());
        for(PlaneResult p:session.planes)for(String key:selected){Roi original=p.rois.get(key);if(original==null)continue;boolean focal=p.faNames.contains(key);
            if(p.placeholder&&(image==p.classImage||session.isClassViewer(image)))continue;
            if(image==session.source&&(p.z!=image.getZ()||p.t!=image.getT()||original.getCPosition()!=image.getC()||focal&&(p.faChannel==0||p.faChannel==p.sfChannel)))continue;
            if(image!=session.source){if(session.isResultViewer(image)){if(p!=session.viewerPlane(image)||session.isFaViewer(image)&&!focal||session.isSfViewer(image)&&focal)continue;}else if(!(image==p.faLabels&&focal)&&!(image==p.sfLabels&&!focal)&&image!=p.classImage)continue;}
            Roi r=AtomicFiles.copyRoi(original);if(image!=session.source)r.setPosition(0);r.setProperty("FilAdh.ID",null);r.setProperty("FilAdh.Highlight","true");r.setStrokeColor(Color.WHITE);r.setStrokeWidth(3);r.setFillColor(null);overlay.add(r);
        }overlay.selectable(false);overlay.setDraggable(false);return overlay;
    }
    public int deleteFromImage(ImagePlus image){synchronized(session){if(!session.allowDeletion)return 0;PlaneResult p=planeFor(image);if(p==null)return 0;
        boolean focal=image==p.faLabels||session.isFaViewer(image)||image==session.source&&image.getC()==p.faChannel;
        if(image==session.source&&image.getC()!=p.faChannel&&image.getC()!=p.sfChannel){session.reviewStatus("Choose the focal adhesion or actin channel first.");return 0;}
        Roi region=image.getRoi();boolean area=region!=null&&region.isArea()&&region.getProperty("FilAdh.ID")==null;
        List<String> remove=new ArrayList<String>();
        if(area){Set<Integer> touched=new HashSet<Integer>();int[] labels=focal?p.fa:p.sf;if(labels==null)return 0;Rectangle b=region.getBounds().intersection(new Rectangle(0,0,p.width,p.height));for(int y=b.y;y<b.y+b.height;y++)for(int x=b.x;x<b.x+b.width;x++)if(region.contains(x,y)&&labels[y*p.width+x]>0)touched.add(labels[y*p.width+x]);for(String key:p.rois.keySet())if(p.faNames.contains(key)==focal&&touched.contains(p.ids.get(key)))remove.add(key);}
        else for(String key:selected)if(p.rois.containsKey(key)&&p.faNames.contains(key)==focal)remove.add(key);
        if(remove.isEmpty()){session.reviewStatus("Draw an area or click an object first. Delete affects only this channel and Z/T plane.");return 0;}
        Map<PlaneResult,List<String>> objects=new LinkedHashMap<PlaneResult,List<String>>();objects.put(p,remove);remove(objects);if(area)image.deleteRoi();return remove.size();
    }}
}
