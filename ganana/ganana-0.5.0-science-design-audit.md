# Ganana 0.5.0 – Science & Design candidate

Status: candidate, not a certified or production release. The original 0.4.0 APK and 0.4.2 keypad preview remain untouched.

## Implemented
- Adopted the 0.4.2 standalone full-screen keypad and preserved typed expressions.
- Strict decimal parser for catalogue numeric fields and list tokens: valid Western/Nepali grouping; rejects malformed separators, hexadecimal, NaN, and overflow.
- Exact BigInteger fraction operations with normalized signs, zero-denominator rejection, and input length bounds.
- Whole-number and workload validation for prime factors, GCF, LCM and permutations. LCM with zero is zero; GCF of all zero is undefined here.
- Matrix bounds, removal of absolute pivot cutoff and overflow-prone integer rounding; floating-point limitations disclosed.
- Trig retains very small nonzero results and handles exact quadrantal angles.
- Flat-to-reducing loan rate solver expands bracket; EMI validates inputs, distinguishes fees from instalments and charts payment components.
- Calorie and nutrition tools show maintenance estimates/illustrative splits rather than fixed deficit or surplus recommendations.
- Separate input/result cards, accessible labels and 48dp segmented controls, contrast-rich gradient answer blocks, explicit errors, result copying and explanation panels.
- Home prioritizes quick tools and preserves Nepal-themed design.

## Actual local verification
Pure Java catalogue and bundled calendar data compiled using JDK 21; a minimal Android-free Tool shim provided only Nepal-local date and registry entry constructor.
185 direct catalogue formulas passed defaults; 18 linked catalogue aliases were excluded. 658 assertions covered nonempty/non-NaN result rows and numeric regressions. This is a smoke/targeted regression test, not an independent proof of all formulas.
Added Android Gradle JUnit regression tests for the numeric parser, fraction overflow, integer domains, tiny determinant/inverse and trig. Gradle Android build and UI/device tests still required.

## Remaining validation before production
- Verify all alternate inputs, boundaries, locale, orientation, font scaling, accessibility and physical devices.
- Independently reconcile Nepal rates, tariffs, taxation, forex freshness and other jurisdiction-specific financial assumptions against authoritative primary sources.
- Medical tools are approximate educational models, not diagnoses or individual prescriptions; clinically validate each formula and population.
- Confirm official BS date tables separately; projected calendar, tithi, Panchang and saait are estimates, not verified official dates or scientific predictions.
- Validate specialized noncatalogue screens, security, clipboard behavior and Android signing/update compatibility. Preview has a distinct package and debug certificate; do not replace the stable APK.
