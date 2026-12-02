"""Forward record, scored 17 Nov 2026 with prices of 13 Nov 2026 (last close in the price data).

Sources (Sharesansar comparison tables, images read by hand):
  FY 2082/83 (mid-July 2026): "Unveiling Q4 2082/83 ..." published 18 Aug 2026
      net profit 82/83 and restated 81/82 (tot.jpeg), loans (loans.jpeg), deposits (cdd.jpeg),
      EPS (ppp.jpeg), net worth per share (net worth per.jpeg), CAR (car.jpeg), paid-up capital (paid up.jpeg)
  FY 2081/82 (mid-July 2025): "Unveiling Q4 2081/82 ..." published 17 Aug 2025
      overall table (com nutshell.jpg): loans, deposits, capital, net worth per share
      net profit 81/82 vs 80/81 (c dis.png): FY 80/81 profit
  Q1 2083/84 (mid-Oct 2026), published 3 Nov 2026: CAR (mbl.PNG) - used only to check no bank is below 11%.
Units: Rs arba; per-share figures in Rs; ratios in %.
RBBL (Rastriya Banijya Bank) is not listed on NEPSE and is left out of the scoring but kept in system totals.
"""

# FY 82/83: (net profit, restated profit 81/82, loans, deposits, EPS, NWPS, CAR, paid-up capital)
FY8283 = {
    "ADBL":  (2.63, 3.73, 247.15, 347.22, 16.11, 233.99, 13.29, 19.73),
    "CZBIL": (2.09, 1.28, 170.14, 231.73, 13.53, 160.51, 12.47, 15.50),
    "EBL":   (5.06, 4.83, 235.57, 316.02, 36.95, 256.47, 12.23, 13.72),
    "GBIME": (6.22, 5.07, 439.35, 669.17, 16.34, 183.14, 12.10, 38.12),
    "HBL":   (1.48, 0.12, 227.78, 351.58, 6.56, 177.48, 11.69, 22.58),
    "KBL":   (7.38, 1.81, 270.92, 402.74, 28.17, 170.80, 13.55, 26.23),
    "LSL":   (3.13, 4.06, 306.54, 424.38, 11.64, 177.02, 12.03, 26.78),
    "MBL":   (2.14, 1.88, 163.99, 220.50, 15.44, 169.91, 13.21, 15.08),
    "NABIL": (7.90, 5.92, 460.32, 592.56, 27.74, 247.28, 12.37, 32.05),
    "NBL":   (4.50, 3.07, 243.59, 415.18, 30.63, 287.70, 13.66, 14.69),
    "NICA":  (0.18, -3.87, 192.02, 343.68, 1.22, 172.32, 11.10, 14.92),
    "NIMB":  (2.74, 4.33, 321.34, 526.63, 8.05, 197.71, 12.27, 34.13),
    "NMB":   (4.01, 2.85, 249.76, 315.12, 19.53, 181.80, 12.73, 22.28),
    "PCBL":  (4.11, 3.20, 226.44, 277.74, 19.63, 175.80, 12.87, 20.95),
    "PRVU":  (-0.24, 0.87, 214.55, 348.04, -1.02, 140.92, 11.83, 23.54),
    "RBBL":  (4.55, 2.83, 332.08, 686.14, 29.14, 358.68, 11.40, 15.64),
    "SANIMA":(3.55, 2.57, 195.88, 249.12, 24.92, 188.42, 13.10, 15.58),
    "SBI":   (2.04, 1.81, 146.08, 212.83, 18.04, 194.73, 13.74, 11.33),
    "SBL":   (3.51, 3.36, 233.87, 327.02, 21.84, 225.90, 13.19, 18.29),
    "SCB":   (2.85, 3.01, 66.03, 147.68, 28.38, 225.77, 18.13, 10.04),
}

# FY 81/82 as first published: (capital, net profit, deposits, loans, NWPS)
FY8182 = {
    "ADBL":  (19.29, 4.15, 293.57, 213.14, 243.40),
    "CZBIL": (14.77, 1.29, 211.50, 168.96, 155.42),
    "EBL":   (12.94, 4.92, 298.82, 213.62, 247.39),
    "GBIME": (38.12, 6.20, 550.63, 411.79, 177.63),
    "HBL":   (21.66, 1.51, 309.16, 232.86, 175.07),
    "KBL":   (26.23, 2.12, 364.64, 260.95, 142.19),
    "LSL":   (24.35, 4.12, 367.05, 275.04, 186.63),
    "MBL":   (11.62, 2.01, 184.18, 141.64, 163.79),
    "NABIL": (27.06, 7.13, 524.63, 412.80, 235.58),
    "NBL":   (14.69, 3.77, 332.02, 221.70, 259.81),
    "NICA":  (14.92, 0.16, 319.07, 224.12, 197.90),
    "NIMB":  (34.13, 6.76, 472.35, 326.93, 197.38),
    "NMB":   (18.37, 3.28, 280.93, 229.12, 177.50),
    "PCBL":  (19.40, 4.02, 263.36, 210.46, 173.72),
    "PRVU":  (23.54, 5.44, 342.19, 230.37, 162.00),
    "RBBL":  (15.64, 3.82, 500.41, 294.19, 341.59),
    "SANIMA":(13.58, 2.57, 223.95, 176.44, 168.83),
    "SBI":   (10.50, 1.80, 199.60, 134.97, 188.59),
    "SBL":   (14.09, 3.40, 280.32, 214.54, 219.97),
    "SCB":   (10.04, 3.03, 125.34, 72.71, 216.96),
}

# FY 80/81 net profit (as shown in the Aug 2025 table)
NP8081 = {"NABIL": 6.20, "NIMB": 4.11, "GBIME": 6.14, "PRVU": 0.51, "EBL": 3.70, "ADBL": 2.90, "LSL": 2.92,
          "PCBL": 3.51, "RBBL": 2.55, "NBL": 0.03, "SBL": 3.08, "NMB": 2.24, "SCB": 3.28, "SANIMA": 2.40,
          "KBL": 0.0046, "MBL": 1.05, "SBI": 2.00, "HBL": 1.24, "CZBIL": 1.32, "NICA": 0.70}

# Latest CAR, mid-Oct 2026 (Q1 2083/84)
CAR_Q1 = {"SCB": 19.01, "NBL": 13.64, "SBI": 13.62, "KBL": 12.67, "ADBL": 12.55, "NMB": 12.53, "PCBL": 12.42,
          "SANIMA": 12.37, "SBL": 12.29, "NIMB": 12.17, "CZBIL": 12.08, "LSL": 11.96, "PRVU": 11.83, "EBL": 11.78,
          "MBL": 11.76, "NABIL": 11.67, "RBBL": 11.53, "GBIME": 11.32, "HBL": 11.19, "NICA": 11.12}

PROMOTER_PCT = {"SCB": 70.0}     # others assumed at the usual 51/49 split (unverified)
