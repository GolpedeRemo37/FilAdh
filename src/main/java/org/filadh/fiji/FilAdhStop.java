package org.filadh.fiji;
import ij.plugin.PlugIn;
import org.filadh.fiji.v41.BatchEngine;
public final class FilAdhStop implements PlugIn { public void run(String arg){BatchEngine.stopCurrent();} }
