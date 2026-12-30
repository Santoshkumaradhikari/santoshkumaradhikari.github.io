# Ganana Tools Studio — web implementation and validation
30 December 2026 · second expansion batch

## Scope and implementation
- 25 named reference sites researched; 1,356 link-derived candidate records, including overlapping tools, aliases and some guide/category records. The current source register is not a claim of complete site parity. Dynamically hidden items and external datasets are not assumed present. Each entry has a status and source link.
- 133 independently implemented numeric calculator forms, 46 digital operations including periodic cash-flow IRR, statistics and CSV, plus QR, password/UUID, Gregorian dates and timer; existing exact scientific calculator remains.
- Land: WGS84 ellipsoidal parcel/path/radius estimates via GeographicLib, Proj4js UTM conversion, local GPS capture, optional OpenStreetMap tiles, scored trace image/PDF with two-point scale calibration, saved points, CSV/GeoJSON/KML, on-screen calibration and angle diagram. No legal survey, imagery accuracy, elevation or population claim.
- PDF: client-side merge, extraction/reorder, delete, rotation, crop, text watermark, numbering, supported AcroForm flatten, image/text to PDF, selectable text extraction, raster image export, raster compression and basic metadata. Existing same-site PDF.js and PDF-Lib assets loaded locally; no arbitrary editable Office conversion, encryption removal, OCR or secure redaction claim. Image canvas resize, crop, mirror, rotate, grayscale, watermark and JPEG target ceiling (not an exact-size guarantee).
- Nepal land units use square-foot factors in the government school mathematics table (5,476 ft²/ropani, 72,900 ft²/bigha) and the exact SI foot. Slight disagreement in rounded published metric figures is disclosed.
- Engineering models are limited to preliminary estimates; actual local standards, structural validation, approved district rates and procurement data need separate source reconciliation. Tax and utility rate scenarios cannot be represented as legal or actual tariffs. Health estimates are educational.

## Reproducible checks
- `node ganana/toolkit-tests.cjs`: 1,476 checks passed: all 133 calculator defaults, invalid/blank/out-of-bounds input rejection, independent deterministic comparisons, land unit consistency, Heron/formula examples, geodesic reference distances, polygon crossing rejection, UTM round trips, finance and health formula checks, PDF range/fit logic and digital conversions.
- 26 simulated DOM interactions passed in jsdom, including calculator search/selection/state, source filters, QR, password, dates, map data, trace, UTM and ruler. Canvas and map rendering mocked for that test. No physical GPS accuracy established.
- 13 actual PDFLib checks from synthetic local multi-page inputs via DOM passed (merge, reorder, deletion, rotate, crop, page number, watermark, metadata and rejection of deletion of all pages). Full visual raster/phone/printer stress and OCR or Office conversion remain unverified.
- All new JavaScript syntax checks passed. New pages have unique IDs and expected local paths (including the previously published Ganana scientific and academic pages). Existing Android packages are not modified.

## Primary references
- Nepal government's grade 9 mathematics textbook: https://giwmscdnone.gov.np/media/pdf_upload/Mathematics%20Grade%209%20%28English%20Translation%29%20Part%201_lnvm4wp.pdf#page=122
- BIPM SI Brochure: https://www.bipm.org/en/si-brochure-9
- GeographicLib geodesics: https://geographiclib.sourceforge.io/html/js/
- Leaflet: https://leafletjs.com/ ; OpenStreetMap attribution: https://www.openstreetmap.org/copyright
- NIDDK eGFR equation: https://www.niddk.nih.gov/research-funding/research-programs/kidney-clinical-research-epidemiology/laboratory/glomerular-filtration-rate-equations/adults
- Reference-site inventory: source-register.html. Do not interpret an automatically matched basic equivalent as complete competitor feature parity.


## Second batch
- Added 44 numeric forms: surface and volume quantities, surveyed level arithmetic and nominal tyre geometry, generic finance cash-flow models including APR, affordability, debt consolidation, savings goals, valuation, grades, basic macro arithmetic, unit conversions, probability and matrix operations.
- Added 15 digital operations: text transforms, URL parsing without requests, hashing/HMAC, escaped CSV HTML, IPv4 CIDR, WCAG contrast, linear regression, amortisation CSV, work hours and weighted descriptive statistics.
- Registry: 1,356 historical source-listing rows remain; 151 working equivalents, 345 related basic tools, 85 working/basic alternatives, 23 companion workspace rows, 66 editorial/language guides, 4 exclusions and 682 pending listings. These are source records, not unique feature counts. Alias corrections recognise already functioning EMI, construction-cost, slope, trace and other forms; do not imply full parity.
- WCAG 2.2 text contrast source: https://www.w3.org/WAI/WCAG22/Understanding/contrast-minimum
- IPv4 point-to-point /31 convention: RFC 3021 (https://www.rfc-editor.org/rfc/rfc3021).
- All finance models are cash-flow illustrations, not official APR, payroll, benefit, taxation or lending determinations. Engineering models are geometry/quantity/physics calculations, not professional structural design. Calorie and nutrient inputs are arithmetic scenarios, not personal prescriptions.
- Second-batch 20 additional simulated DOM interaction checks passed: calculator input and reset, search, amortisation schedule, color contrast, subnet, and reference status filters.
