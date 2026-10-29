package org.filadh.distribution;

import net.imagej.updater.*;
import net.imagej.updater.util.Progress;
import java.io.*;
import java.nio.file.*;
import java.util.*;

/** Separate, explicitly invoked maintainer entry point. Never called by staging, tests or Maven builds. */
public final class PublishUpdateSite extends CommandLine {
    private PublishUpdateSite(Path fiji,UpdateSiteTool.Manifest manifest)throws Exception{
        super(fiji.toFile(),100);files=new PreparedFiles(fiji,manifest);files.read();
        UpdateSite site=files.getUpdateSite(UpdateSiteTool.SITE,true);
        if(site!=null&&!UpdateSiteTool.URL.equals(site.getURL()))throw new IOException("Use a clean publisher Fiji, not the loopback installation-test client or another site's configuration.");
        if(site==null)site=files.addUpdateSite(UpdateSiteTool.SITE,UpdateSiteTool.URL,"webdav:Guillermo_Rey",".",0);
        site.setURL(UpdateSiteTool.URL);site.setHost("webdav:Guillermo_Rey");site.setUploadDirectory(".");site.setActive(true);
    }
    public static void main(String[] args){try{publish(args);}catch(RuntimeException e){throw e;}catch(Exception e){throw new IllegalStateException("Publishing failed",e);}}
    private static void publish(String[] args)throws Exception{
        if(args.length!=3||!"--confirm-publish=FilAdh".equals(args[2]))throw new IllegalArgumentException("Publishing is disabled without explicit --confirm-publish=FilAdh. Usage: <manifest.json> <publisher-Fiji-root> --confirm-publish=FilAdh");
        Path manifestPath=Path.of(args[0]);var manifest=UpdateSiteTool.read(manifestPath);Path fiji=Path.of(args[1]);
        if(!UpdateSiteTool.SITE.equals(manifest.name)||!UpdateSiteTool.URL.equals(manifest.url))throw new IOException("Unexpected upload destination");
        for(var entry:manifest.files){Path installed=UpdateSiteTool.inside(fiji,entry.path);if(!Files.isRegularFile(installed)||!UpdateSiteTool.sha256(installed).equals(entry.sha256))throw new IOException("Publisher file missing/different: "+entry.path+". Copy the prepared payload into the publisher Fiji first.");}
        // Authentication and upload are performed by the standard ImageJ Updater/WebDAV plugin.
        setUserInterface();PublishUpdateSite publisher=new PublishUpdateSite(fiji,manifest);
        List<String> arguments=new ArrayList<>(List.of("--site",UpdateSiteTool.SITE));for(var entry:manifest.files)arguments.add(entry.path);
        publisher.upload(arguments);
    }
    static final class PreparedFiles extends FilesCollection {
        private final UpdateSiteTool.Manifest manifest;
        PreparedFiles(Path fiji,UpdateSiteTool.Manifest manifest){super(fiji.toFile());this.manifest=manifest;}
        @Override public String downloadIndexAndChecksum(Progress progress){
            try{
                String warning=super.downloadIndexAndChecksum(progress);
                new Checksummer(this,progress).updateFromLocal(manifest.files.stream().map(e->e.path).toList());
                apply(this,manifest);return warning;
            }catch(Exception e){throw new IllegalStateException("Cannot prepare exact FilAdh upload metadata",e);}
        }
    }
    /** Applies resource dependencies after automatic scanning, before the Updater uploads anything. */
    static void apply(FilesCollection files,UpdateSiteTool.Manifest manifest)throws IOException{
        for(var entry:manifest.files){
            FileObject file=files.get(entry.path);if(file==null)throw new IOException("Not registered: "+entry.path);
            if(file.updateSite!=null&&!file.updateSite.equals(UpdateSiteTool.SITE))throw new IOException("Refusing to shadow "+file.updateSite+": "+entry.path);
            file.updateSite=UpdateSiteTool.SITE;
            Set<String> existing=new TreeSet<>();for(Dependency dependency:file.getDependencies())existing.add(dependency.filename);
            Set<String> desired=new TreeSet<>();for(String dep:entry.dependencies)desired.add(FileObject.getFilename(dep,true));
            boolean changed=!existing.equals(desired)||!new TreeSet<>(file.getPlatforms()).equals(entry.platform.isEmpty()?Set.of():Set.of(entry.platform));
            for(String dep:existing)file.removeDependency(dep);
            for(String dep:entry.dependencies)file.addDependency(dep,0,false);
            file.replaceList("Platform",entry.platform.isEmpty()?new String[0]:new String[]{entry.platform});
            file.description="FilAdh "+manifest.version+" — "+entry.path;
            if(changed&&file.getStatus()==FileObject.Status.INSTALLED)file.setStatus(FileObject.Status.MODIFIED);
        }
    }
}
