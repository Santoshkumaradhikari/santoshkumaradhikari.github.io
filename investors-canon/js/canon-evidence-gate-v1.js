/* Academic revision 2026-12-30: conservative presentation/decision gate.
   Does not compute, modify or replace the frozen rubric or rc3 engine. */
(function(root) {
  "use strict";
  const num = v => (typeof v === "number" || typeof v === "string" && v.trim() !== "") && Number.isFinite(Number(v)) ? Number(v) : null;
  const yes = v => v === true || v === "yes";
  const validDate = v => typeof v === "string" && /^\d{4}-\d{2}-\d{2}$/.test(v) &&
    !Number.isNaN(Date.parse(v+"T00:00:00Z")) && new Date(v+"T00:00:00Z").toISOString().slice(0,10) === v;

  // A defensive presentation check only. The frozen engine still computes the rubric.
  const validTotal = score => score && typeof score.total === "number" &&
    Number.isInteger(score.total) && score.total >= 0 && score.total <= 100;
  const eligibleScore = score => validTotal(score) && score.total >= 55 &&
    score.complete === true && score.provisional === false &&
    score.cls && typeof score.cls === "object" && !Array.isArray(score.cls) &&
    score.excluded !== true && score.capped !== true &&
    Array.isArray(score.capReasons) && score.capReasons.length === 0 &&
    num(score.flaggedPts) === 0;
  function evidence(input, score, today) {
    input = input || {}; score = score || {};

    const issues = [], alerts = [];
    const st = input.status || {};
    const cls = score.cls || {};
    const issue = s => issues.push(s);
    const alert = s => alerts.push(s);
    const confirmed = input.hard_review === "documented";
    const promoterVerified = confirmed && st.promoter === "verified";
    const auditVerified = confirmed && st.audit === "verified";
    if (!confirmed)
      issue("Review every hard-limit flag, including negative answers, against dated regulator and issuer records.");
    if (!input.source_note || !String(input.source_note).trim())
      issue("Enter the evidence register or source references and keep them with the saved calculation.");
    if (!validDate(today) || !validDate(input.cutoff_date) || !validDate(input.price_date) ||
        input.cutoff_date > today || input.price_date > input.cutoff_date)
      issue("Enter valid price and data cut-off dates; price must be available by the cut-off and cut-off must not be future-dated.");
    if (yes(input.repeated_selling))
      alert((promoterVerified ? "Documented" : "Reported, not independently verified") + " repeated promoter selling: do not buy until the existing hard-limit rule is resolved, even if pledge data are missing.");
    const pledge = num(input.pledged);
    if (pledge !== null && pledge > 50)
      alert((promoterVerified ? "Documented" : "Reported, not independently verified") + " promoter pledge exceeds 50%: independent hard-limit review required even if holding change is missing.");
    if (["qualified_serious_or_going_concern","adverse_disclaimer_undisclosed_rpt"].includes(input.audit))
      alert((auditVerified ? "Documented" : "Reported, not independently verified") + " adverse audit category: do not act until the source and applicable hard-limit rule are established.");
    if (yes(input.problematic) || yes(input.disclaimer) || yes(input.fraud))
      alert("A hard-limit flag was entered. This calculator does not establish a regulator or court finding; check the actual record and do not buy.");
    if (cls.lender) {
      if (!["yes","no"].includes(input.prior_breach_review))
        issue("Three-year capital breach status is unknown; do not assume false.");
      else if (yes(input.prior_breach_review) !== yes(input.breach_3y))
        issue("Three-year capital breach review disagrees with the candidate engine field.");
      if (!yes(input.system_verified))
        issue("Class loan-growth evidence is not verified.");
      if (!["yes","no"].includes(input.credit_peak_review))
        issue("Credit-peak status is unknown; do not assume false.");
      else if (yes(input.credit_peak_review) !== yes(input.credit_peak))
        issue("Credit-peak review disagrees with the candidate engine field.");
      if (input.capital_rules_review !== "documented")
        issue("Verify current class- and institution-specific capital requirements, including all required layers.");
    }
    if (cls.insurer && !yes(input.solvency_official))
      issue("Insurer solvency needs a dated official source and applicable rules.");
    if (!["yes","no"].includes(input.tests_met))
      issue("Board attendance and audit-committee tests are unanswered.");
    if (Array.isArray(input.div_cash) && Array.isArray(input.div_payout)) {
      input.div_payout.forEach((x,i) => {
        const v = num(x);
        if (v !== null && v < 0)
          issue("Payout year "+(i+1)+": a negative payout percentage is not a valid positive-profit payout ratio.");
        else if (yes(input.div_cash[i]) && v === null)
          issue("Payout year "+(i+1)+": cash-paying year has no usable payout ratio.");
      });
    }
    if (cls.precod && num(input.moat) === 8)
      issue("Pre-COD maximum moat input needs verified operating proof; candidate result must not be used.");
    if (cls.hydro && input.hydro_buyer_review !== "documented")
      issue("Verify the actual buyer and contract concentration; do not treat an assumed buyer flag as evidence.");
    const flagged = num(score.flaggedPts);
    if (flagged === null || !Number.isInteger(flagged) || flagged < 0 || flagged > 100)
      issue("Evidence coverage is outside the 0–100 point range.");
    else if (flagged > 0)
      issue("Candidate includes non-verified material points. This conservative decision overlay does not approve purchases from such a score; the registered score and bands are unchanged.");
    if (!validTotal(score) || !Array.isArray(score.capReasons) ||
        !score.cls || typeof score.cls !== "object" ||
        typeof score.complete !== "boolean" || typeof score.provisional !== "boolean")
      issue("Candidate score is malformed or missing. No purchase sizing is permitted.");
    if (score.excluded || score.capped || score.capReasons && score.capReasons.length || score.total < 55)
      alert("The unchanged candidate score reports an exclusion, hard cap or score below 55. No new order.");
    if (!score.complete || score.provisional)
      issue("The candidate score remains incomplete or provisional.");
    return {state:alerts.length ? "blocked" : issues.length ? "review" : "screen-only",
            alerts, issues, version:"academic-evidence-gate-v1.1"};
  }

  function sizing(input, score, gate) {
    input = input || {}; score = score || {}; gate = gate || {};
    const fields = ["money","invested_equity","active","adv20","sector_now","sector_pct","holding",
      "cash_after_costs","free_float_room","value_estimate"];
    const v = Object.fromEntries(fields.map(k=>[k,num(input[k])]));
    const issues = [];
    if (gate.state !== "screen-only") issues.push("Evidence screen has unresolved checks.");
    if (!eligibleScore(score)) issues.push("Candidate total or eligibility is invalid or no longer cleared; rerun the evidence screen.");
    if (input.exposure_review !== "documented") issues.push("Verify the entire portfolio ledger, fees, both denominators and look-through fund exposures.");
    if (fields.some(k=>v[k] === null)) issues.push("Enter every sizing input; missing values are not zero.");
    if (issues.length) return {max:null,issues};
    const denominator = Math.min(v.money,v.invested_equity);
    if (v.money<=0 || v.invested_equity<=0 || v.invested_equity>v.money || v.active<0 ||
        v.cash_after_costs<0 || v.adv20<=0 || v.free_float_room<0 || v.holding<0 ||
        v.sector_now<v.holding || v.sector_now>denominator || v.sector_pct<=0 || v.sector_pct>30 ||
        v.value_estimate<=0)
      return {max:null,issues:["Invalid or inconsistent sizing values. Use the same as-of dates and denominator; nonzero liquidity required."]};
    const price = num(input.price);
    if (price===null || price<=0 || price>0.65*v.value_estimate)
      return {max:0,issues:["Current price does not establish the existing 35% margin-of-safety gate."]};
    const m = /(\d+(?:\.\d+)?)%-(\d+(?:\.\d+)?)%/.exec(score.ceiling || "");
    const ceiling = m ? Number(m[2]) : 0;
    if (ceiling<0 || ceiling>8) return {max:null,issues:["Candidate band ceiling outside existing limits."]};
    const residuals = {
      "Band issuer residual": Math.max(0,denominator*ceiling/100-v.holding),
      "Liquidity residual": Math.max(0,v.adv20/2-v.holding),
      "Sector residual": Math.max(0,denominator*v.sector_pct/100-v.sector_now),
      "Season allowance":v.active,
      "Fee-adjusted cash":v.cash_after_costs,
      "Free-float / stricter applicable residual":v.free_float_room
    };
    if (score.cls && score.cls.lender) {
      const lenders = num(input.lenders_now);
      if (lenders===null || lenders<v.sector_now || lenders>denominator)
        return {max:null,issues:["Enter current combined direct and fund look-through lender exposure; must include this sector."]};
      residuals["35% combined lender residual"] = Math.max(0,denominator*0.35-lenders);
    }
    return {max:Math.min(...Object.values(residuals)),residuals,denominator,issues:[]};
  }
  const api={evidence,sizing};
  if (typeof module !== "undefined" && module.exports) module.exports=api; else root.CanonAcademicGate=api;
})(typeof globalThis !== "undefined" ? globalThis : this);
