// Indices start at 1. This example processes Z1 and time frames 1, 3 and 5.
run("FilAdh", "input=[D:/Experiment/STACK.tif] output=[D:/Experiment/results] fa_channel=3 sf_channel=2 classify=true review=false all_series=false all_z=false all_t=false z=1 t_indices=1,3,5 rescale=true target_pixel_um=0.108");
