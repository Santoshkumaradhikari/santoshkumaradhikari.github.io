# Ganana 0.3.2 Preview: explanation and formula audit

## What is now available inside the app

Open any tool and choose **Show explanation and formula**. Its offline guide has three parts: **What this means**, **How the result is worked out**, and **Worked example and limits**. It defines inputs and units where they matter and distinguishes exact arithmetic from estimates, conventions, fiscal rules and screening. Long help is optional, so it does not hide the calculator fields. The original **How it works** notes remain available on catalogue screens.

The data includes 26 built-in guides plus entries for the full 203-entry catalogue: 75 financial, 30 fitness and health, 38 mathematics, and 60 other. Nineteen catalogue entries are shortcuts that open existing tools; they use those built-in guides. That is 210 distinct tool screens. A build test maps the published guide IDs to the calculator registry, rejects duplicate/orphaned IDs, and fails if any screen lacks a guide.

## Audit findings

| Finding | Correction and interpretation |
| --- | --- |
| Numeric lists silently dropped words and accepted non-finite values. This could produce a plausible but false statistic or investment result. | Reject the entire malformed list instead of keeping only recognizable numbers. Reject invalid filled numeric fields and display the error even when the previous result had no subtitle. |
| BS date offsets silently truncated fractions, and integer arithmetic could overflow with very large pasted values. | Require whole, non-negative offsets and an explicit Add or Subtract choice. Use bounded arithmetic and documented month-end adjustment. |
| The adult BMI tool could show adult categories for minors, gave a personalized water recommendation from weight alone, and presented a fixed weekly loss target. | Require an adult age, distinguish Asian public-health action points from adult categories, remove the unsupported personal hydration prescription and fixed loss target, and label energy needs as estimates. |
| Health calculators blurred population estimates and individual advice. | Correct the estimated fertile window, remove certainty about weight loss, hydration and smoking outcomes, validate high-impact inputs, and explain limitations including uncertainty and screening versus diagnosis. |
| The GPA screen silently skipped marks if credits were invalid; the VAT tool could interpret invalid fields as zero. | Reject filled invalid rows and state that GPA is estimated. Reject invalid VAT amounts/rates and explain optional charges as scenarios, not legal advice. |
| Panchang text suggested a narrow error without a measured uncertainty bound. Bonus and rights text implied market value stays the same. | Distinguish the traditional model from official observances; describe a theoretical reference adjustment, not a price guarantee. |

## Source references for scientific and high-stakes items

- [NOAA Global Monitoring Laboratory: solar calculations](https://gml.noaa.gov/grad/solcalc/calcdetails.html), [Nepal Ministry of Home Affairs: BS 2083 holiday list](https://moha.gov.np/en/page/government-and-public-holidays-in-2083), and [Nepal Rastra Bank reference foreign exchange rates](https://www.nrb.org.np/forex/).
- [CDC adult BMI screening categories](https://www.cdc.gov/bmi/adult-calculator/bmi-categories.html), [WHO expert consultation on Asian BMI action points](https://pubmed.ncbi.nlm.nih.gov/14726171/), [original Mifflin–St Jeor resting energy equation](https://pubmed.ncbi.nlm.nih.gov/2305711/), and [National Academies water intake reference](https://www.nationalacademies.org/read/10925/chapter/2).
- [ASRM: natural fertility and the fertile window](https://www.asrm.org/practice-guidance/practice-committee-documents/optimizing-natural-fertility-a-committee-opinion-2021/), [ACOG due-date methods](https://www.acog.org/clinical/clinical-guidance/committee-opinion/articles/2017/05/methods-for-estimating-the-due-date), [NIDDK adult eGFR equations](https://www.niddk.nih.gov/research-funding/research-programs/kidney-clinical-research-epidemiology/laboratory/glomerular-filtration-rate-equations/adults), and [CDC pregnancy weight guidance](https://www.cdc.gov/maternal-infant-health/pregnancy-weight/).
- [IRD FY 2083/84 natural-person rate note](https://ird.gov.np/content/13609/tax-rate-for-natural-persons-for-the/), [Nepal Gazette listed-share remission](https://dop.gov.np/content/14487/2083-76-ari-40-2083-5-31/), [NEA domestic tariff table](https://nea.org.np/uploads/shares/Tarrif_rates/Consumer_Tarrif_data.pdf), and [CFPB guidance on mortgage PMI](https://www.consumerfinance.gov/ask-cfpb/when-can-i-remove-private-mortgage-insurance-pmi-from-my-loan-en-202/).

## Verification boundary

Formula review, worked examples, registry checks and automated regression tests do not prove every output under every possible input, establish regulatory compliance, or replace device or professional review. No physical-phone or TalkBack run was available. Refreshed exchange rates depend on the source and date, official holidays can supersede the data file, financial rates can change, and health estimates are not decisions or diagnoses. For precise construction, electrical, legal, tax, or medical decisions, use qualified local advice and current official sources.

### Additional finance checks

The source also limits calculation terms before long simulations, keeps retirement withdrawals on the same timing convention in both views, rejects impossible remittance comparisons and fee-inclusive rates, and does not show negative required sales. US-only items such as retirement accounts and mortgage programmes are illustrative; see [IRS retirement distributions](https://www.irs.gov/publications/p590b), [VA funding fee guidance](https://www.va.gov/housing-assistance/home-loans/funding-fee-and-closing-costs/) and [HUD mortgage-insurance guidance](https://www.hud.gov/sites/dfiles/OCHCO/documents/2023-05hsgml.pdf). Rent-versus-buy is an undiscounted simplified scenario, not a complete investment comparison.

### Additional mathematics and everyday checks

The release can show both valid triangle solutions when the supplied side–side–angle data are ambiguous. It also checks numerical domains and units in selected rounding, sampling, half-life, duration, dilution, location and networking tools. The electrical and weather tools present results as estimates with different applicability limits, not equipment ratings or safety guarantees.

The confidence-interval example uses a z approximation, not a Student t interval for small samples. The [NOAA heat-index equation](https://www.wpc.ncep.noaa.gov/html/heatindex_equation.shtml) is not a safe exposure threshold. See also [NIH on variable sleep stages](https://www.nhlbi.nih.gov/health/sleep/stages-of-sleep).
