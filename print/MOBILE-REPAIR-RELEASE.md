# Nepal Print 0.9.0 — Mobile Repair Preview

A separate Android 9+ test installation and an updated browser workspace. Keep earlier versions and export important files first; this test does not migrate app-local files. Based on the published 0.8.0 Document Edition (not a downgrade).

## Mobile interface repairs
- The Android toolbar now uses a compact brand, Printers and Menu. Menu contains Recover local work, Print jobs and Printer readiness & help. Display cutouts and system bars are respected; the bundled web page does not duplicate the brand.
- Output controls no longer float over the home screen or tool cards. The current-work status shows progress and errors near the top, with a Preview & print shortcut. The preview has direct Layout and Prepare/print links. All controls remain in normal scroll flow.
- The scan quality chooser is a single scrollable native view with real High detail (up to 4096 px), Standard (3200 px) and Compact (2400 px) radio choices and an explicit Create PDF action. Android's default message/list collision is avoided. Back/cancel returns to the same page with edits preserved. The selected quality maps directly to export settings; no enlargement or silent compression change.
- Scan review has a scrollable control panel, larger preview toggle, adaptive portrait/landscape layout and small-screen/large-type filter grouping. Crop checkpoints are saved when dragging ends and before export. Unclear automatic edges are identified without pretending a crop worked. Output dimensions are upper limits, not the screen preview resolution.
- After a successful scan, print setup opens the sheet preview and selects the scan's A4 or US Letter paper, all pages, single-page layout, default automatic quality and no previous job's grayscale/poster/booklet settings. Page images are retained in compatible vector layouts. Image-only output reports its actual reason (sample, photo, grayscale, compatibility or unsupported PDF), rather than a misleading generic warning.
- Existing PDF forms, true annotations, selected-region raster redaction, searchable OCR, batch filters, local recovery, library, local tools, calibrator and privacy guards remain. The app itself has no Internet permission; the chosen Android printer/share service may transmit an exported document.

## Validation
The signed release is gated by existing local PDF, permissions, recovery, native adapter and searchable text tests; real Chromium tests on compact/large mobile portrait, landscape and desktop; synthetic photo-to-PDF quality/layout and tool click checks; Android unit/build/lint and APK signature/version. Source and checksums accompany the release. This is not a physical camera/printer or real Samsung touch test. Preserve originals, compare output and use the 100 mm ruler calibration for physical precision.

## Quick phone test
1. Open this test app. Tap Home → New scan (or import photos). Tap Preview & print and check no panel covers the tools.
2. Review a page, toggle Enlarge preview then Show editing tools, choose Original/Auto clean, rotate or crop. Use scan should open the three quality choices. Tap Back to review, check your editing state, then choose Compact or High detail and Create PDF.
3. Confirm the scan appears directly at Sheet preview, uses matching A4/Letter paper, and no prior grayscale or booklet setting remains. Open Layout if you want to change settings, prepare and preview before invoking Android's print dialog.
4. Rotate the handset, test larger system font and both light/dark mode. Test with a real printer separately. 
