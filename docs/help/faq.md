# Workflow questions

## Are biological channels detected automatically?

For multichannel images, choose channels explicitly; sample channel numbers are acquisition-specific. A single-channel image uses its only channel automatically. No biological stain is identified.

## Can a run stay in the background?

Yes. Saving is automatic. Uncheck Show results for a single image to suppress new windows. Multiple independent sources already save without opening an arbitrary final image.

## Do classifier arrows undo corrections?

No. Straight arrows browse input files, with matched inputs moving together. Curved Undo/Redo arrows affect review corrections.

## Can the classifier delete supplied objects?

No. It changes filament classes and supports Undo/Redo for those changes. Deletion remains available in main FilAdh segmentation review.

## Can ROI Manager be closed?

Yes. Closing it does not delete objects or saved files. Reopen it when needed.

## Why do CSV windows close on frame change?

They show the active plane. Saved files remain; windows do not accumulate through a stack.

## Are binary masks equivalent to object labels?

Not at crossings or contacts: binary connected foreground becomes one object. Separate IDs preserve supplied identities.
