# Ganana 0.5.0 – Academic Accuracy candidate, revised 30 December 2026

**Scope:** the revised browser scientific calculator and a separately testable Android Science & Design candidate. This is not a certified scientific instrument, independent clinical/legal review, or replacement production APK. The regular 0.4.4 APK and prior 0.4.2 isolated keypad APK are unchanged. Source patch rebased from 0.4.0 to the current 0.4.4 source baseline.

## Numerical correctness
- Browser and candidate Android keypad use the same bounded exact rational engine. Integer, decimal, percent, rational and whole-power arithmetic remains exact, including large scientific-notation integers, fractions, and terminating decimals. Irrational or transcendental operations use explicit approximate floating-point values. Display notation does not round stored values; copying returns the stored numeric expression rather than a rounded display label. Exact values are bounded to 1,024 digits in numerator/denominator. Factorial/combinations are capped at 170; powers are bounded to prevent runaway work.
- Regression examples: 0.1+0.2=0.3; 9007199254740993.1−9007199254740992.1=1; (1/3)×3=1; 60 choose 30=118264581564861424; 10^-300×10^-300=10^-600 (not zero). Tangent at 90° is undefined, and near-quadrant ambiguity is rejected. Exp(−1000) is rejected rather than reported as exact zero. Radians and scientific functions use numerical approximations.
- Android catalogue numeric parser rejects malformed grouping, inputs that underflow to zero, exact integers which would silently round, invalid filled values and blank defaulted required values. BigInteger fraction operations; bounded matrix dimensions, integer domains and long computations. Classic typed native calculator is explicitly approximate, distinct from exact keypad.
- Random integers: unbiased secure bounded rejection sampling and bounded no-replacement partial shuffle; invalid counts/bounds are rejected instead of silently clamped. Password entropy is a theoretical estimate for independent uniform draws, not a security guarantee.
- BS age: clamped whole calendar-month anchors followed by elapsed days, avoiding negative day components and restoring date reconstruction. Next AD birthday preserves leap-day birth convention. Calendar projection remains separate from official date/holiday data.

## Financial corrections
- Property investment uses month-zero cash, actual month-end payments and sale proceeds for annual effective cash-flow IRR where a unique root exists; separate nonannualised total cash return. This is a simplified scenario excluding rent, maintenance and some taxes/costs, not a recommendation.
- More stable annuity compounding (log1p/expm1), positive payment-rate root guard, explicit payoff beyond computation limit, bond coupon-period constraint and at-par tolerance, ROI annualisation only for nonnegative terminal receipt, arithmetic/geometric returns with -100% floor for ordinary unlevered returns, payback/discount-rate domain, depreciation and down-payment checks. No new fiscal rules presumed.
- Earlier 0.5 candidate improvements include focused health maintenance estimates rather than personal calorie prescriptions, improved numeric input and explanatory cards. Health estimates remain screening or educational arithmetic and require appropriate clinical review.
- Links and version labels on landing page distinguish tested web feature vs older APK vs source-only candidate. Rates are bundled scenarios, not real-time law, settlement, a tax return or a clinical diagnosis.

## Verification
- 2,065 Node checks: exact arithmetic examples, independent cross-product comparisons for 2,000 seeded rational operations, errors, units, notation, state persistence, parser and exact web/native engine parity.
- 59 real JUnit 4.13.2 tests locally compiled with Java 21 and a minimal Android-free Tool shim. These include 185 directly executed catalogue formulas with default inputs; 18 linked aliases were excluded, not counted as distinct formulas. 346 additional single-choice alternatives: six explicit input/domain errors and zero empty answers/exceptions; 1,131 output rows inspected in the expanded smoke run. Clamped BS age reconstruction sampled across entire bundled span.
- Remaining: full Android Gradle unit/build verification and actual Android device, TalkBack, font scaling and physical mobile runtime; every combination of inputs, numerical error bounds and regulatory/clinical expert validation. The actual source patch will be tested by the existing isolated preview CI workflow. Do not replace the stable APK without original signer and upgrade/real-device proof.

## Sources (check date and jurisdiction before consequential use)
- BIPM SI Brochure: https://www.bipm.org/en/si-brochure-9
- NIDDK adult eGFR: https://www.niddk.nih.gov/research-funding/research-programs/kidney-clinical-research-epidemiology/laboratory/glomerular-filtration-rate-equations/adults
- CDC adult screening: https://www.cdc.gov/bmi/adult-calculator/bmi-categories.html
- ACOG due-date guidance: https://www.acog.org/clinical/clinical-guidance/committee-opinion/articles/2017/05/methods-for-estimating-the-due-date
- IRD FY2083/84 natural person rate note: https://ird.gov.np/content/13609/tax-rate-for-natural-persons-for-the/ (listing accessible; attachment and all detailed payroll cases not independently reconciled in this pass)
- NRB FX reference: https://www.nrb.org.np/forex/
- Government holidays: https://moha.gov.np/en/page/government-and-public-holidays-in-2083
- Prior source and scope register: /ganana/ganana-0.3.2-audit.html

Automated test coverage is not comprehensive academic certification. All calculators must be interpreted according to input assumptions, date, units and applicability. No investment, health, legal or safety-critical decision should be based solely on an app result.

Reproduce the Node checks after applying the isolated source patch in a clean checkout: `git apply ganana/ganana-0.5.0-science-design-source.patch` then `node tools/test-ganana-academic.js`.
