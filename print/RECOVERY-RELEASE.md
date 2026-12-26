# Nepal Print 0.7.0 Safety & Recovery Preview
**Separate Android 9+ test app and updated local web document workspace. Not a stable or validated top-three replacement.**

This release responds to the 17 findings in the 26 December audit of the exact 0.6.0 package. It preserves the existing print layouts, camera/photo batch review, PDF tools and local study functions.

## Safety and reliability

- Staged document open: reject invalid replacement while retaining prior document and original download.
- Reviewed scans and prepared imports: do not discard the original draft until the generated PDF has been accepted; native recoverable files and a Recover screen, with explicit retry/discard.
- Native save checks successful provider close; keeps prepared output for retry when cancelled or failed. A failed destination can contain partial bytes; check it before using. Recovery files are app-private and have a documented retention period. Save important originals separately.
- Explicit PDF permission checks, signed-PDF transformation detection, and form/subset fidelity guards. Save exact original for existing signatures/forms; do not treat cropping or visible overlays as secure redaction.
- Explicit page selection for large documents and visible-copy alternative; safe image-based subset is intentionally lossy (no hidden text/forms/links). Vector page copying with risky annotations is blocked rather than claimed to remove confidential information.
- Bounded photo decoding and output; invalid photos get a file-specific rejection, and older asynchronous placement previews are invalidated.
- Clear-session cancels in-progress recap generation and clears session text; optional local file retention is separate, if enabled. Study passage coverage is disclosed; no generative AI.
- Native photo recovery, scan preset crop policy, local output sharing, improved resource limits; honest print calibration and Android print-service dependence.

## Verification

Published only if existing and added regression suites pass; native unit tests, build, lint, non-debuggable verification, package identification, no direct INTERNET permission, signature and SHA-256 checks must pass before deployment. Desktop/browser synthetic tests exercise valid source retention and exact-byte output. These tests do not prove all device behaviors, meaningfully perfect security, physical print accuracy, or all external storage-provider behavior.

Previous installations remain separate because test-package and signer migration has not been independently validated. Export important work to a device folder before uninstalling an older build; the website can be used directly.

## Remaining limits

Full existing-PDF text replacement, certificate-based signature workflows, comprehensive accessibility and archival validation, exact editable Office conversions, full cloud collaboration and generative AI are not provided. Physical S24 Ultra/Pixel 6 Pro scanning and actual printer tests remain outstanding. The native scanner and browser camera depend on device/browser support; read capture/output limits carefully.

## Searchable PDF OCR

The signed Android app now offers an explicit, local searchable-PDF OCR copy for clean image-only PDFs: up to 20 pages and 100 MiB, English/Latin or Nepali/Devanagari script. It keeps page images intact and adds an invisible text layer. The shared PDF text-layer engine passed desktop PDFBox and Poppler extraction/pixel-preservation fixtures. Actual text recognition on the two target phones requires testing, and the browser workspace does not offer native OCR. Encrypted, signed, annotated, existing-text and interactive form PDFs are not silently rewritten. Bundled unmodified Noto font files include OFL notices.

Browser batch import now limits each decoded source to 24 megapixels and a 16,000-pixel edge before safe resizing; use native Android sampled import for larger camera photographs. The optional 20-file/200 MiB IndexedDB library saves only explicitly chosen local copies, is not a separately encrypted vault, and can be cleared. Browser drafts do not survive full tab/process death; durable interrupted scan recovery is native Android only.
# Nepal Print 0.7.0 Safety & Recovery — web changes

Changes are based on the exact published Nepal Print 0.6.0 Document Studio web source audited 26 December 2026. This is the web portion; Android native draft, provider, OCR and print changes are separate.

| Audit | Changes in web candidate | Remaining limits |
|---|---|---|
| P01, P03, P04 | Stage and validate PDF/image candidates before replacing the existing document. PDF parser, password, permission and first-page geometry checks must pass. Return explicit boolean and file identity; only dismiss a tool result after its new copy is actually open. Native incoming stream acknowledgment follows successful open. Browser scan review stays open with original photos and filter/crop choices if new PDF fails to open. Warn before abandoning an open browser scan. | Browser memory drafts do not survive tab/system process death. Android recovery is a separate implementation. Opening checks are not exhaustive validation of every PDF page. |
| P02 | Android save/open callback distinguishes chooser launch from confirmed save; browser download requested, not confirmed. | Provider close/readback/retry native-side testing needed. |
| P05 | Shared explicit permission policy rejects unauthorized copy/extraction, modification and high-quality image export; restricted print-only documents may be printed only at an appropriate allowed resolution. No unencrypted image export through Compress for restricted materials. | OS printer dialogs can choose destinations independently. PDF password/permissions are honored conservatively; unsupported encrypted transformations are refused. |
| P06 | Object-graph inspection detects signature-related fields/dictionaries and refuses rewriting; selected-page vector export and transformed layout refuse interactive form loss, protected/signature-bearing documents. Byte-identical original can retain existing signatures and forms. Original forms remain fillable through supported edits; visual printing is labelled. Annotated vector subsets are refused because linked objects can survive selection. Image-only copy uses newly rendered pixels and explicit consent, not source objects. | This is not digital signature verification, true redaction, or a claim that visible sensitive pixels are erased. Crop hides content and is not redaction. Some unrelated source hidden resources could remain in unannotated vector copies; do not use as confidential deletion. |
| P07 | Unambiguous page scope; >100-page documents start with blank explicit range, selection and omission count; confirmation for omitted pages. Underlying selected page operation can read up to 1,000 source pages; organized output remains bounded. Compress >32 pages starts with blank explicit selection and displays omitted count. | Browser memory requires batch limits. |
| P08 | Invalidate/abort recording and speech on reading reset/clear, prevent stale video callbacks and downloads, clear current workspace/browser draft/recents/stars/study spaces explicitly. Separate persistent library and native recovery deletion. | Physical media recorder/Android speech testing remains. Once a user has actually saved or shared a file, workspace deletion does not revoke that external copy. |
| P09, P13 | Validate each photo by serialized bounded actual decode; malformed inputs excluded with reason. Browser supports JPEG/PNG/WebP, rejects unknown headers or >24 MP / 16,000 edge source before decoder. Scaled bitmap must honor edge/12 MP output cap. Native sampled import recommended for very high-resolution photography/HEIC. Output and cumulative encoding budgets apply, and browser/native save output both bounded 100 MiB. | Browser codec may still use temporary buffers; real low-memory/large-format tests pending. Some high-resolution camera files require Android native path. |
| P14 | Cancel stale placement requests on page changes, modal close, or source change. Map preview taps through 0/90/180/270-degree CropBox-relative coordinates. | Requires actual device UI/coordinate validation; special PDF user unit and crop geometry tested at helper level. |
| P15 | Mark explicit source-page coverage, extracted text truncation, 12,000-passage cap and index count in reading UI and TXT exports. | This is extractive search and study, not semantic AI. |
| P16 | Raster browser print reports the 0.2 mm pagination adjustment; exact generated PDF dimensions and vector calibration ruler remain available. | Real printer margins and scaling must be measured. |
| P17 | Optional explicit indexedDB file copies, up to 20 files / 200 MiB. Search saved filenames, reopen, remove individual copy, clear all saved copies; no automatic save or sync. Current session list and study space clearly separate. Native user can separately clear recovery copies. | Browser private library is not an encrypted vault; browser/OS may clear storage. Keep important documents elsewhere. Explicit file copies only; no cross-device sync or persistent study topics. |

New card: **Searchable OCR copy (Android only)**, 1–20 image-only PDF pages, Latin/Devanagari script; native conversion must reject encrypted, signed, form, already searchable or annotated PDFs. Browser has no OCR engine and clearly states Android-only. OCR is approximate and must be reviewed.

## Verified
- 63 new assertions in `node tests/safety-recovery.test.mjs`: permission cases, signed and form fixture, exact original bytes, unsafe annotation link subset refusal, freshly generated image-only PDF with no copied attachment/name/annotation/metadata sentinel, 250-page source explicit selection, rotated placement, decoder fallback, malformed admission, truncation and storage limits, handoff/cancellation wiring.
- All existing JS suites passed (244 checks as counted in original report), including original page-layout and PDF operation suites, reading/quiz and Office smoke suites.
- Pure JS and synthetic fixture tests do not certify actual Android process recovery, browser codec memory on phones, OCR precision on user documents or physical printers.
