# Nepal Print 0.8.0 — Document Edition Preview

A separate Android 9+ test installation of Nepal Print, with the same document workspace available on the website. The previous 0.7.0 Recovery Preview remains available. Export important files before removing any older app: installed-app data is not migrated.

## Document edition changes

- Interactive AcroForm filling: supported existing text boxes, checkboxes, radio buttons, dropdowns and option lists, including multiselect when supported. Required/read-only fields are handled; field values and appearances are saved in a new PDF. Latin-font limitations apply; the app does not design new interactive fields, implement XFA, or execute form calculations.
- Standard PDF annotations: sticky notes, highlight, underline, strikeout and outlined rectangle markups with actual PDF annotation dictionaries and appearance streams. This is separate from visible text/image overlay. An annotation is not redaction.
- Permanent selected-region redaction: mark regions by drawing on a page preview or by using percentage coordinates. Every page in the resulting document is freshly rendered; marked pixels are overwritten before lossless image encoding. The new image-only PDF carries over no original source PDF objects, hidden text, attachments, metadata or link actions. Original files remain unchanged elsewhere. All pages lose selectable text and interactive content. Inspect the marked regions and final PDF before sharing. A document with sensitive content outside the selected regions will still display that content in the output. Supported limits: 1–20 pages, 128 marks, 100 MiB file limit; encrypted, signed, form-containing and annotated/link-bearing source documents are refused.
- Device safety: additional independently tested native redaction engine is included for compatible controlled calls. The shared web UI is the main user-facing redaction implementation on web and Android. Prior recovery, selected-page visible-copy, local file library, print calibration, capture/filter, study and offline searchable English/Devanagari OCR remain available.
- Accessibility and usability refinements in tool dialogs, including keyboard focus, touch targets and responsive layout.
- A synthetic document quality test pack is available beside the release. It includes measurable print/scan geometry, ground-truth OCR and form/redaction fixtures; no personal files or external upload are required.

## Verification

The release workflow runs existing browser/unit/regression suites, new document-edition tests, real mobile-sized Chromium tests, native unit/build/lint checks, a desktop PDFBox adapter redaction regression, searchable text-layer extraction, and signed APK/package checks. Source ZIP and APK hashes accompany the release. Desktop adapter validation is not an Android hardware test.

## Limits and responsible use

No promise of perfect confidentiality or market ranking. The visible redaction copy intentionally sacrifices vector/searchable/interactive fidelity. Arbitrary replacement of existing PDF text and images, high-fidelity editable Office round trips, advanced form design and certificate signing are not complete. The native OCR recognizer, camera, physical printer, accessibility services and real-device performance require separately recorded tests. Printed dimensions depend on printer/driver settings; use the calibration document. Some optional keyboard, speech or system print services may use network independently; the APK itself has no Internet permission.
