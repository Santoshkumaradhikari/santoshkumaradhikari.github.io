# Ganana Tools Studio — web implementation and validation
30 December 2026 · fourth expansion batch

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


## Third batch: local language and document creation
- Added three language conversion paths plus Romanized-to-legacy convenience: Preeti to Unicode, Unicode to Preeti, Romanized to Unicode and Romanized to Preeti. Engine pinned to https://github.com/iammanoj807/nepali-unicode-tools/tree/3f12807b3bb8ddacdba7a561a64805e8c20b1c25, MIT copyright (c) 2026 Manoj Kumar Thapa; full notice distributed. Original engine unchanged apart from attribution comments. No font binary included. Mixed scripts, unsupported glyphs and ambiguous transliteration require human review; no claim of lossless conversion.
- Local PDF header/footer, Bates numbers, rotation-aware page number placement, selectable text to escaped HTML, metadata and selected PDF structural indicators. Privacy report does not sanitise a PDF or attest that it is free of active or hidden content.
- Seven printable authoring templates: plain notes, CSV table, CV, letter/letterhead, invoice, contact card and flyer. Escaped text, decimal integer invoice calculation with per-line half-up rounding to two decimal places, user-entered tax rate; no statutory invoice certification. Browser print can save PDF, but layout/font depend on browser.
- 1,476 existing core checks still pass; 76 independent language, rotated-stamp geometry, invoice and HTML-escaping checks; 5 upstream test groups passed; 21 real PDFLib DOM checks (including headers, footers, Bates numbering and privacy); 27 document maker simulated DOM checks. PDF rendering/printing on physical phones and conversion accuracy across unusual legacy documents are not independently certified.
- Source inventory remains 1,356 rows: 162 working equivalents, 363 related basic, 85 working/basic, 23 companion, 66 guide/reference, 4 excluded and 653 pending. New mappings reflect tested implementations and limitations, not complete competitor parity.

## Fourth batch: broader mathematics, practical finance and quantity calculators
- 44 new independently implemented numeric forms (177 total) and 6 new digital operations (52 total). New models cover emergency funds, credit utilisation, net worth, mortgage recast, interest-only payments, effective annual yield, home proceeds, payroll/contribution/fee scenarios, budget templates, gold ratio, two-purchase DCA, expiry-only educational option payoff, event budget, fuel comparison, preliminary material/lumen/geometric quantities, vectors, AAS triangle, aspect ratios, remainder, logarithm, rounding, amount concentration, dilution, horsepower, GDP expenditure identity, data transfer and basic sports/measurement arithmetic.
- Digital additions: type-7 quartiles/IQR, integer prime factorisation, exact finite-decimal fractions, canonical Roman numerals 1–3999, approximate CSV row reduction (12×12, near-singular warning) and uniform random integers. Numeric input now rejects blank or malformed decimal inputs instead of silently treating them as zero.
- All 3,954 regression/independent checks and 30 simulated browser UI checks passed, including every form's default and field-level invalid input rejection; independently computed worked fixtures, negative and zero cases, bounded random integer and matrix checks. No actual medical risk, statutory tax/payroll, loan eligibility, electrical safety, structural design, or official pricing is claimed.
- Reference: IUPAC amount concentration definition, https://goldbook.iupac.org/terms/view/A00295 ; standard SI conversion factors including horsepower https://www.nist.gov/pml/special-publication-811/nist-guide-si-appendix-b-conversion-factors/nist-guide-si-appendix-b8 ; CFPB annual yield disclosure methodology https://www.consumerfinance.gov/rules-policy/regulations/1030/a/ (the calculator uses a simplified constant-rate scenario, not a legally compliant disclosure); credit utilisation context https://www.consumerfinance.gov/ask-cfpb/how-do-i-get-and-keep-a-good-credit-score-en-318/ (no score prediction).
- 1,356 source-listing records remain: 207 working equivalents, 481 related basic, 85 working/basic, 23 companion, 66 guide/reference, 4 excluded and 490 pending. These include aliases and overlap; 163 reduced pending records is not a count of newly built unique tools.
