# TI 74xx tier-A datasheet audit

This file records only pin/function information read from manufacturer datasheets.
A device must not be added to the library until its own entry is present here and
the matching `PROGRESS:` comment has been updated.

## 7442 — audited; implementation pending

**TI source:** [SN7442A / SN74LS42, 4-Line BCD to 10-Line Decimal Decoders](https://www.ti.com/lit/gpn/SN74LS42) (SDLS109, revised March 1988), package/pin-configuration page 1 and function-table page 4.

**Package:** SN7442A is N-package DIP16; SN74LS42 is D or N package. This library uses DIP16.

**DIP16 pin table (TI top view):**

| Pin | Signal | Direction |
|---:|---|---|
| 1 | 0 | OUT |
| 2 | 1 | OUT |
| 3 | 2 | OUT |
| 4 | 3 | OUT |
| 5 | 4 | OUT |
| 6 | 5 | OUT |
| 7 | 6 | OUT |
| 8 | GND | IN |
| 9 | 7 | OUT |
| 10 | 8 | OUT |
| 11 | 9 | OUT |
| 12 | D | IN |
| 13 | C | IN |
| 14 | B | IN |
| 15 | A | IN |
| 16 | VCC | IN |

**TI function-table rows read (D C B A; outputs 0 through 9):**

| Decimal row | D C B A | Output driven LOW |
|---:|:---:|---:|
| 0 | 0000 | 0 |
| 1 | 0001 | 1 |
| 2 | 0010 | 2 |
| 3 | 0011 | 3 |
| 4 | 0100 | 4 |
| 5 | 0101 | 5 |
| 6 | 0110 | 6 |
| 7 | 0111 | 7 |
| 8 | 1000 | 8 |
| 9 | 1001 | 9 |

For invalid BCD input rows 1010 through 1111, TI specifies all ten outputs HIGH.
Each valid row has exactly one LOW output; all other decimal outputs are HIGH.

**Second-source check:** no independent manufacturer pin-and-function sheet was available in this audit. Mark this part **single-source** (TI only); no secondary source was used to invent or fill any row.

## 74138 — audited; implementation pending

**TI source:** [SN74LS138](https://www.ti.com/lit/gpn/SN74LS138), datasheet SDLS014 (December 1972, revised March 1988), package pin assignment page 1 and function table page 2.

**Package:** SN74LS138 is offered in D or N 16-pin package; this library uses **DIP16 (N)**. The package pin assignment is explicitly labelled D or N.

**DIP16 N top-view pin table (TI):**

| Pin | Signal | Direction / polarity |
|---:|---|---|
| 1 | A | IN |
| 2 | B | IN |
| 3 | C | IN |
| 4 | G2A | IN, active LOW |
| 5 | G2B | IN, active LOW |
| 6 | G1 | IN, active HIGH |
| 7 | Y7 | OUT, active LOW |
| 8 | GND | IN |
| 9 | Y6 | OUT, active LOW |
| 10 | Y5 | OUT, active LOW |
| 11 | Y4 | OUT, active LOW |
| 12 | Y3 | OUT, active LOW |
| 13 | Y2 | OUT, active LOW |
| 14 | Y1 | OUT, active LOW |
| 15 | Y0 | OUT, active LOW |
| 16 | VCC | IN |

TI defines (G2^* = G2A + G2B). Therefore the enabled condition is exactly G1=H, G2A=L, G2B=L.

**TI function-table rows read (page 2):**

| G1 | G2* | C | B | A | Y0..Y7 |
|---|---|---|---|---|---|
| X | H | X | X | X | H H H H H H H H |
| L | X | X | X | X | H H H H H H H H |
| H | L | L | L | L | L H H H H H H H |
| H | L | L | L | H | H L H H H H H H |
| H | L | L | H | L | H H L H H H H H |
| H | L | L | H | H | H H H L H H H H |
| H | L | H | L | L | H H H H L H H H |
| H | L | H | L | H | H H H H H L H H |
| H | L | H | H | L | H H H H H H L H |
| H | L | H | H | H | H H H H H H H L |

Here H=1, L=0, X=don't-care. The selected output is LOW; all others are HIGH. The first two rows disable all outputs.

**Second-source cross-check:** Nexperia [74HC138/74HCT138](https://assets.nexperia.com/documents/data-sheet/74HC_HCT138.pdf), revision 10 (26 February 2024), pages 3–4, confirms the same 16 terminal positions for its SO16 pinout, the two active-LOW enables plus one active-HIGH enable, the same three disable conditions, and the eight active-LOW decoder rows. Its signal names are A0/A1/A2 and E1/E2/E3; these correspond by pin position and polarity to TI A/B/C and G2A/G2B/G1. TI alone is used for SN74LS138's DIP/N package assignment.

## 74139 — audited; implementation pending

**TI source:** [SN74LS139A](https://www.ti.com/lit/gpn/SN74LS139A), datasheet SDLS013 (December 1972, revised March 1988), DIP/N pin assignment and function table on page 1.

**Package:** TI explicitly lists SN74LS139A in D or N 16-pin package. Library package: **DIP16 (N)**.

**DIP16 N top-view pin table (TI):**

| Pin | Signal | Direction / behavior |
|---:|---|---|
| 1 | 1G | IN, active LOW enable |
| 2 | 1A | IN, select bit A |
| 3 | 1B | IN, select bit B |
| 4 | 1Y0 | OUT, active LOW |
| 5 | 1Y1 | OUT, active LOW |
| 6 | 1Y2 | OUT, active LOW |
| 7 | 1Y3 | OUT, active LOW |
| 8 | GND | IN |
| 9 | 2Y3 | OUT, active LOW |
| 10 | 2Y2 | OUT, active LOW |
| 11 | 2Y1 | OUT, active LOW |
| 12 | 2Y0 | OUT, active LOW |
| 13 | 2B | IN, select bit B |
| 14 | 2A | IN, select bit A |
| 15 | 2G | IN, active LOW enable |
| 16 | VCC | IN |

**TI function table (page 1), independently applies to decoder 1 and decoder 2:**

| G | B | A | Y0 | Y1 | Y2 | Y3 |
|---|---|---|---|---|---|---|
| H | X | X | H | H | H | H |
| L | L | L | L | H | H | H |
| L | L | H | H | L | H | H |
| L | H | L | H | H | L | H |
| L | H | H | H | H | H | L |

H=HIGH, L=LOW, X=irrelevant. Each decoder is independent. When its enable is HIGH, all four outputs are HIGH. When enabled LOW, exactly one output goes LOW, selected by BA=00/01/10/11.

**Second-source cross-check:** Nexperia [74HC139/74HCT139](https://assets.nexperia.com/documents/data-sheet/74HC_HCT139.pdf), Rev.6 (29 February 2024), page 3, pinning/function tables. It independently confirms both decoder enable polarities, the four active-LOW output rows, and the corresponding terminal numbers: 1/15 enables; 2/3 and 14/13 address pairs; 4–7 and 12–9 output groups; 8=GND; 16=VCC. Nexperia uses SO16 package; TI remains the authority for DIP16 N. **Not single-source.**

## 74148 — audited; implementation pending

**TI source:** [SN74LS148](https://www.ti.com/lit/gpn/SN74LS148), datasheet SDLS053B (October 1976, revised May 2004), package pin configuration page 1 and **'148/'LS148 function table page 3**.

**Package:** TI identifies SN74148/SN74LS148 for D, N, or NS package; the order table explicitly lists SN74LS148N as PDIP-N. Library package: **DIP16 (N)**.

**DIP16 N top-view pin table (TI):**

| Pin | Signal | Direction / behavior |
|---:|---|---|
| 1 | 4 | IN, active LOW data input 4 |
| 2 | 5 | IN, active LOW data input 5 |
| 3 | 6 | IN, active LOW data input 6 |
| 4 | 7 | IN, active LOW data input 7 |
| 5 | EI | IN, active LOW enable |
| 6 | A2 | OUT, active LOW encoded bit 2 |
| 7 | A1 | OUT, active LOW encoded bit 1 |
| 8 | GND | IN |
| 9 | A0 | OUT, active LOW encoded bit 0 |
| 10 | 0 | IN, active LOW data input 0 |
| 11 | 1 | IN, active LOW data input 1 |
| 12 | 2 | IN, active LOW data input 2 |
| 13 | 3 | IN, active LOW data input 3 |
| 14 | GS | OUT, active LOW group-select |
| 15 | EO | OUT, enable output |
| 16 | VCC | IN |

**TI function table (page 3), rows transcribed in input order 0,1,2,3,4,5,6,7:**

| EI | 0 | 1 | 2 | 3 | 4 | 5 | 6 | 7 | A2 | A1 | A0 | GS | EO |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| H | X | X | X | X | X | X | X | X | H | H | H | H | H |
| L | H | H | H | H | H | H | H | H | H | H | H | H | L |
| L | X | X | X | X | X | X | X | L | L | L | L | L | H |
| L | X | X | X | X | X | X | L | H | L | L | H | L | H |
| L | X | X | X | X | X | L | H | H | L | H | L | L | H |
| L | X | X | X | X | L | H | H | H | L | H | H | L | H |
| L | X | X | X | L | H | H | H | H | H | L | L | L | H |
| L | X | X | L | H | H | H | H | H | H | L | H | L | H |
| L | X | L | H | H | H | H | H | H | H | H | L | L | H |
| L | L | H | H | H | H | H | H | H | H | H | H | L | H |

H=HIGH, L=LOW, X=irrelevant. Input 7 has highest priority; input 0 has lowest priority. With EI=H the encoder is disabled and all five outputs are HIGH. With EI=L and all data inputs HIGH, A2/A1/A0 and GS are HIGH while EO is LOW. When any data input is LOW, the highest-priority active input is encoded and GS is LOW, EO is HIGH.

**Second-source cross-check:** ST [M74HC148](https://www.st.com/resource/en/datasheet/cd00000265.pdf), document CD00000265, pages 1–2, independently confirms DIP pin assignments, active-LOW data input behavior, the same priority ordering, and all ten rows of the truth table. The ST variant is HC rather than LS, but is explicitly pin/function compatible with the 74-series 148. **Not single-source.**

## 7447 — audited; implemented with BI/RBO input-only limitation

**TI source:** [SN74LS47 shared SN74LS47/SN74LS48 datasheet](https://www.ti.com/lit/ds/symlink/sn74ls47.pdf), SDLS111 (March 1974, revised March 1988), page 1 package pin configuration and page 3 function table T1.

**Package:** SN74LS47 is listed in D or N 16-pin packages; use **DIP16 (N)**.

**DIP16 N top-view pin table (TI page 1):**

| Pin | Signal | Direction / behavior |
|---:|---|---|
| 1 | B | BCD input, weight 2 |
| 2 | C | BCD input, weight 4 |
| 3 | LT | active-LOW lamp-test input |
| 4 | BI/RBO | IN only in this model; active-LOW blanking input |
| 5 | RBI | active-LOW ripple-blanking input |
| 6 | D | BCD input, weight 8 |
| 7 | A | BCD input, weight 1 |
| 8 | GND | IN |
| 9 | e | active-LOW segment output |
| 10 | d | active-LOW segment output |
| 11 | c | active-LOW segment output |
| 12 | b | active-LOW segment output |
| 13 | a | active-LOW segment output |
| 14 | g | active-LOW segment output |
| 15 | f | active-LOW segment output |
| 16 | VCC | IN |

**TI function table T1 (page 3):** columns are function, LT, RBI, D C B A, BI/RBO, then a b c d e f g. Segment ON=LOW and OFF=HIGH. All sixteen BCD/invalid-code rows are recorded below in a,b,c,d,e,f,g order as ON=1 and OFF=0; the test runs each row through the flattened chip with BI/RBO=HIGH, RBI=HIGH and LT=HIGH.

| D C B A | a b c d e f g |
|---|---|
| 0000 | 1111110 |
| 0001 | 0110000 |
| 0010 | 1101101 |
| 0011 | 1111001 |
| 0100 | 0110011 |
| 0101 | 1011011 |
| 0110 | 0011111 |
| 0111 | 1110000 |
| 1000 | 1111111 |
| 1001 | 1110011 |
| 1010 | 0001101 |
| 1011 | 0011001 |
| 1100 | 0100111 |
| 1101 | 1001111 |
| 1110 | 0001111 |
| 1111 | 0000000 |

Additional TI control rows: BI/RBO=L blanks every segment; RBI=L with BCD=0000 and LT=H blanks zero; LT=L with BI/RBO=H lights every segment. H=HIGH, L=LOW, X=irrelevant.

**Second-source cross-check:** Fairchild [DM74LS47](https://digsys.upc.edu/csd/chips/classic/74LS47.pdf), DS009817, pages 1–2, independently confirms the N16E DIP pin map, active-LOW open-collector segment outputs, the complete T1 truth table, and the wired-AND/cascading notes. **Not single-source.**

**Model limitation:** RBO output not modelled; BI/RBO acts as the blanking input; ripple blanking does not cascade. BI/RBO is deliberately represented as an input-only port, per the agreed reduced model. The seven segment Boolean outputs, lamp test, and RBI-zero blanking are modelled; no RBO sink/output or inter-digit cascade behavior is claimed.

## 7448 — audited; implemented with BI/RBO input-only limitation

**TI source:** Same [SN74LS47/SN74LS48 datasheet](https://www.ti.com/lit/ds/symlink/sn74ls47.pdf), SDLS111, page 1 package pin configuration and page 4 function table T2.

**Package:** SN7448 / SN74LS48 is listed in J or N for SN7448 and D or N for SN74LS48; use **DIP16 (N)**.

**DIP16 N top-view pin table:** identical physical mapping to 7447: 1=B, 2=C, 3=LT (active LOW), 4=BI/RBO (input-only in this model), 5=RBI (active LOW), 6=D, 7=A, 8=GND, 9=e, 10=d, 11=c, 12=b, 13=a, 14=g, 15=f, 16=VCC. Outputs are active-HIGH.

**TI function table T2 (page 4):** segments are ON=HIGH and OFF=LOW. The same 16 T1/T2 digit patterns in a,b,c,d,e,f,g order are implemented as active-HIGH outputs. Additional TI rows: BI/RBO=L forces all segment outputs LOW; RBI=L with BCD=0000 and LT=H blanks zero; LT=L with BI/RBO=H lights all segments HIGH. H=HIGH, L=LOW, X=irrelevant.

**Second-source cross-check:** National Semiconductor [DM74LS48](https://www.hatfon.com/class/INNOVAEditor/assets/Entegreler/74LS48.pdf), TL/F/10172 (January 1992), pages 1–3, confirms the DIP pin map, active-HIGH segment outputs/pull-ups, all T2 rows and BI/RBO wired-AND blanking/ripple notes. **Not single-source.**

**Model limitation:** RBO output not modelled; BI/RBO acts as the blanking input; ripple blanking does not cascade. BI/RBO is deliberately represented as an input-only port, per the agreed reduced model. The seven segment Boolean outputs, lamp test, and RBI-zero blanking are modelled; no RBO sink/output or inter-digit cascade behavior is claimed.

## 74151 — audited; implementation pending

**TI source:** [SN74LS151](https://www.ti.com/lit/gpn/SN74LS151), datasheet SDLS054 (December 1972, revised March 1988), 16-pin package pin configuration page 1 and 151A/LS151/S151 function table page 4.

**Package:** SN74LS151 is D or N 16-pin package; use **DIP16 (N)**.

**DIP16 N top-view pin table (TI page 1):**

| Pin | Signal | Direction |
|---:|---|---|
| 1 | D3 | IN |
| 2 | D2 | IN |
| 3 | D1 | IN |
| 4 | D0 | IN |
| 5 | Y | OUT, selected data |
| 6 | W | OUT, complement of selected data |
| 7 | G | IN, active LOW strobe/enable |
| 8 | GND | IN |
| 9 | C | IN, select bit 2 |
| 10 | B | IN, select bit 1 |
| 11 | A | IN, select bit 0 |
| 12 | D7 | IN |
| 13 | D6 | IN |
| 14 | D5 | IN |
| 15 | D4 | IN |
| 16 | VCC | IN |

**TI function table (page 4):**

| C | B | A | G̅ | Y | W |
|---|---|---|---|---|---|
| X | X | X | H | L | H |
| L | L | L | L | D0 | D̅0 |
| L | L | H | L | D1 | D̅1 |
| L | H | L | L | D2 | D̅2 |
| L | H | H | L | D3 | D̅3 |
| H | L | L | L | D4 | D̅4 |
| H | L | H | L | D5 | D̅5 |
| H | H | L | L | D6 | D̅6 |
| H | H | H | L | D7 | D̅7 |

H=HIGH, L=LOW, X=irrelevant. G high disables the selector and forces Y low/W high. With G low, CBA selects D0–D7 and W is the complement of Y.

**Second-source cross-check:** Nexperia [74HC151/74HCT151](https://assets.nexperia.com/documents/data-sheet/74HC_HCT151.pdf), Rev.11 (11 March 2024), pages 2–4, confirms corresponding pin positions, active-LOW enable, complementary outputs, and the same selection rows. Its package options include SO16/TSSOP16/DHVQFN16, so TI remains the authority for the N-package DIP16 assignment. **Not single-source.**

## 74153 — audited; implementation pending

**TI source:** [SN74LS153](https://www.ti.com/lit/ds/symlink/sn74ls153.pdf), datasheet SDLS055A (December 1972, revised May 2007), DIP/N pin configuration and function table on page 1.

**Package:** TI specifies SN74LS153 in D or N package; use **DIP16 (N)**.

**DIP16 N top-view pin table (TI page 1):**

| Pin | Signal | Direction / behavior |
|---:|---|---|
| 1 | 1G | IN, active-LOW strobe |
| 2 | B | IN, shared select bit B |
| 3 | 1C3 | IN, channel 1 data 3 |
| 4 | 1C2 | IN, channel 1 data 2 |
| 5 | 1C1 | IN, channel 1 data 1 |
| 6 | 1C0 | IN, channel 1 data 0 |
| 7 | 1Y | OUT, channel 1 selected data |
| 8 | GND | IN |
| 9 | 2Y | OUT, channel 2 selected data |
| 10 | 2C0 | IN, channel 2 data 0 |
| 11 | 2C1 | IN, channel 2 data 1 |
| 12 | 2C2 | IN, channel 2 data 2 |
| 13 | 2C3 | IN, channel 2 data 3 |
| 14 | A | IN, shared select bit A |
| 15 | 2G | IN, active-LOW strobe |
| 16 | VCC | IN |

**TI function table (page 1), same for channel 1 and channel 2:**

| B | A | C0 | C1 | C2 | C3 | G̅ | Y |
|---|---|---|---|---|---|---|---|
| X | X | X | X | X | X | H | L |
| L | L | L | X | X | X | L | L |
| L | L | H | X | X | X | L | H |
| L | H | X | L | X | X | L | L |
| L | H | X | H | X | X | L | H |
| H | L | X | X | L | X | L | L |
| H | L | X | X | H | X | L | H |
| H | H | X | X | X | L | L | L |
| H | H | X | X | X | H | L | H |

H=HIGH, L=LOW, X=irrelevant. A and B are common select inputs shared by both four-line sections. Each section has a separate active-LOW strobe; strobe HIGH forces that channel output LOW, and with strobe LOW, BA selects C0/C1/C2/C3.

**Second-source cross-check:** Nexperia [74HC153/74HCT153](https://assets.nexperia.com/documents/data-sheet/74HC_HCT153.pdf), Rev.11 (11 March 2024), pages 3–4, independently confirms the corresponding pin positions, both active-LOW enables, shared select lines, and all nine mux rows. Nexperia package drawings are SO16/TSSOP16; TI remains authoritative for DIP16 N. **Not single-source.**

## 74157 — audited; implementation pending

**TI source:** [SN74157/SN74LS157 shared datasheet](https://www.ti.com/lit/ds/symlink/sn74ls157.pdf), SDLS058 (March 1974, revised March 1988), page 1 DIP/N pin configuration and function table.

**Package:** TI specifies SN74157 in N package; SN74LS157 in D or N. Library package: **DIP16 (N)**.

**DIP16 N top-view pin table (TI page 1):**

| Pin | Signal | Direction / behavior |
|---:|---|---|
| 1 | A/B | IN, common data select |
| 2 | 1A | IN, channel 1 data A |
| 3 | 1B | IN, channel 1 data B |
| 4 | 1Y | OUT, channel 1 selected data |
| 5 | 2A | IN, channel 2 data A |
| 6 | 2B | IN, channel 2 data B |
| 7 | 2Y | OUT, channel 2 selected data |
| 8 | GND | IN |
| 9 | 3Y | OUT, channel 3 selected data |
| 10 | 3B | IN, channel 3 data B |
| 11 | 3A | IN, channel 3 data A |
| 12 | 4Y | OUT, channel 4 selected data |
| 13 | 4B | IN, channel 4 data B |
| 14 | 4A | IN, channel 4 data A |
| 15 | G | IN, active-LOW strobe |
| 16 | VCC | IN |

**TI function table (page 1), repeated for each of the four channels:**

| G | A/B | A | B | Y |
|---|---|---|---|---|
| H | X | X | X | L |
| L | L | L | X | L |
| L | L | H | X | H |
| L | H | X | L | L |
| L | H | X | H | H |

H=HIGH, L=LOW, X=irrelevant. When strobe G is HIGH, outputs are forced LOW. When G is LOW, A/B=LOW selects each channel's A input; A/B=HIGH selects B. The 74157/74LS157 outputs are non-inverting (true data), unlike 74158/74LS158.

**Second-source cross-check:** Nexperia [74HC157/74HCT157](https://xonstorage.z8.web.core.windows.net/pdf/NXP/460325XON.pdf), Rev.8 (28 December 2015), pinning page 3 and function table page 4, independently confirms pin positions 1=S,2/3=1I0/1I1,4=1Y,5/6=2I0/1,7=2Y,8=GND,9=3Y,10/11=3I1/0,12=4Y,13/14=4I1/0,15=E active LOW,16=VCC, as well as the five truth-table rows and true outputs. Nexperia packages are SO16/TSSOP16/DHVQFN16; TI remains the authority for the SN74157 N-package DIP. **Not single-source.**
## 7483 — NEEDS PIN TABLE; not implemented

**Required TI source attempts:**  
- https://www.ti.com/lit/gpn/SN7483A  
- https://www.ti.com/lit/gpn/SN74LS83A  

Neither URL returned an accessible TI part datasheet during this audit. A TI 1984 TTL Data Book (SDYD001, Volume 1) mentions the 83A/LS83A in product information, but that is not the per-part manufacturer datasheet required by the task and does not replace the inaccessible pin/function table. The SN74LS283 datasheet says it is functionally identical to the 83A/LS83A but the terminal arrangement changed; this is specifically not sufficient to infer the 7483 pin map. **No implementation.** Keep listed under NEEDS PIN TABLE until the exact TI 7483/83A pin/function datasheet can be opened.

## 74283 — audited; implemented

**TI source:** [SN74LS283 / SN74283](https://www.ti.com/lit/gpn/SN74LS283), datasheet SDLS095A (October 1976, revised March 1988), page 1 package pin configuration, description, and function table.

**Package:** TI page 1 labels SN74283 as N package and SN74LS283 as D or N package. Library uses **DIP16 (N)**.

**DIP16 N top-view pin table (TI page 1):**

| Pin | Signal | Direction |
|---:|---|---|
| 1 | Σ2 | OUT, sum bit 2 |
| 2 | B2 | IN |
| 3 | A2 | IN |
| 4 | Σ1 | OUT, sum bit 1 |
| 5 | A1 | IN |
| 6 | B1 | IN |
| 7 | C0 | IN, carry input |
| 8 | GND | IN |
| 9 | C4 | OUT, carry output |
| 10 | Σ4 | OUT, sum bit 4 |
| 11 | B4 | IN |
| 12 | A4 | IN |
| 13 | Σ3 | OUT, sum bit 3 |
| 14 | A3 | IN |
| 15 | B3 | IN |
| 16 | VCC | IN |

The 74283 pin order above is the 74283-specific mapping. TI page 1 explicitly says the 283/LS283 functionally match the 83A/LS83A but terminal arrangements changed; no 7483 pins are inferred from this device.

**TI function table (page 1):** the TI table uses A1, B1, A2, B2 as the two low-order bit-pair inputs. It gives outputs Σ1, Σ2, C2 for both possible carry-in values (C0=L and C0=H). Values below are in the order Σ1 Σ2 C2, with H=HIGH and L=LOW.

| A1 B1 A2 B2 | C0=L: Σ1 Σ2 C2 | C0=H: Σ1 Σ2 C2 |
|---|---|---|
| L L L L | L L L | H L L |
| L L L H | L H L | H H L |
| L L H L | L H L | H H L |
| L L H H | L L H | H L H |
| L H L L | H L L | L H L |
| L H L H | H H L | L L H |
| L H H L | H H L | L L H |
| L H H H | H L H | L H H |
| H L L L | H L L | L H L |
| H L L H | H H L | L L H |
| H L H L | H H L | L L H |
| H L H H | H L H | L H H |
| H H L L | L H L | H H L |
| H H L H | L L H | H L H |
| H H H L | L L H | H L H |
| H H H H | L H H | H H H |

TI page-1 note states that A1, B1, A2, B2, C0 determine Σ1, Σ2 and internal carry C2; C2 with A3, B3, A4, B4 then determine Σ3, Σ4 and C4. The regression will exercise all 16 listed rows for both C0 cases, then exhaustively compare the flattened 4-bit device against the integer-addition reference over all 512 input combinations.

**Second-source cross-check:** Philips/NXP [74HC283](https://media.digikey.com/pdf/Data%20Sheets/NXP%20PDFs/74HC283.pdf), Rev.03 (11 November 2004), pin configuration page 4 and function table page 5, confirms corresponding physical pin numbers with synonymous names (S2/S1/S4/S3 for TI Σ2/Σ1/Σ4/Σ3; CIN/COUT for C0/C4), the carry-in/sum/carry-out equation, and active-HIGH/active-LOW examples. It lists the N/DIP16 variant. **Not single-source.**

**Implementation:** the five output expressions are the four full-adder sum bits and carry C4, built from propagate/carry equations starting at C0. The input/output port names preserve TI's Greek Σ labels and pin numbers. The simulation regression exercises all 16 TI low-bit A1/B1/A2/B2 combinations with both C0 values (as part of the exhaustive sweep) and compares all 512 combinations of A[4:1], B[4:1], and C0 with the integer-addition reference.

## 7485 — audited and implemented

**TI source:** [SN7485 / SN74LS85 four-bit magnitude comparator](https://www.ti.com/lit/ds/symlink/sn74ls85.pdf), SDLS123 (March 1974, revised March 1988), page 1 (PDF page 1): DIP16 top-view pin configuration and complete function table. The drawing identifies SN7485 as N package and SN74LS85 as D or N; library uses **DIP16 (N)**.

**DIP16 N top-view pin table (TI page 1):**

| Pin | TI signal | Direction | Model port |
|---:|---|---|---|
| 1 | B3 | IN | B3 |
| 2 | A < B input | IN, cascade | A_LT_B_IN |
| 3 | A = B input | IN, cascade | A_EQ_B_IN |
| 4 | A > B input | IN, cascade | A_GT_B_IN |
| 5 | A > B output | OUT | A_GT_B_OUT |
| 6 | A = B output | OUT | A_EQ_B_OUT |
| 7 | A < B output | OUT | A_LT_B_OUT |
| 8 | GND | IN | GND |
| 9 | B0 | IN | B0 |
| 10 | A0 | IN | A0 |
| 11 | B1 | IN | B1 |
| 12 | A1 | IN | A1 |
| 13 | A2 | IN | A2 |
| 14 | B2 | IN | B2 |
| 15 | A3 | IN | A3 |
| 16 | VCC | IN | VCC |

The _IN and _OUT suffixes distinguish the three cascade inputs from the same-named comparator outputs in the component model; the datasheet pins remain the authority for their physical positions.

**TI function table (page 1):** output columns are A > B, A < B, A = B. H=HIGH, L=LOW, X=irrelevant. Rows are transcribed in significance order, most-significant bit A3/B3 first.

| Comparing inputs | Cascade A>B, A<B, A=B | Outputs A>B, A<B, A=B |
|---|---|---|
| A3 > B3 | X X X | H L L |
| A3 < B3 | X X X | L H L |
| A3 = B3, A2 > B2 | X X X | H L L |
| A3 = B3, A2 < B2 | X X X | L H L |
| A3 = B3, A2 = B2, A1 > B1 | X X X | H L L |
| A3 = B3, A2 = B2, A1 < B1 | X X X | L H L |
| A3 = B3, A2 = B2, A1 = B1, A0 > B0 | X X X | H L L |
| A3 = B3, A2 = B2, A1 = B1, A0 < B0 | X X X | L H L |
| A3 = B3, A2 = B2, A1 = B1, A0 = B0 | H L L | H L L |
| A3 = B3, A2 = B2, A1 = B1, A0 = B0 | L H L | L H L |
| A3 = B3, A2 = B2, A1 = B1, A0 = B0 | X X H | L L H |
| A3 = B3, A2 = B2, A1 = B1, A0 = B0 | H H L | L L L |
| A3 = B3, A2 = B2, A1 = B1, A0 = B0 | L L L | H H L |

TI's page-1 description says lower-significance comparator stages connect their A>B, A<B and A=B outputs to the corresponding cascade inputs of the next, more-significant stage; the least-significant stage uses a high level at its A=B input. This is why the model must preserve the cascade rows (including the two invalid-input combinations), rather than just comparing two unsigned four-bit integers.

**Regression plan:** test every pair A,B in 0..15 with all eight possible three-bit cascade-input states (2,048 vectors), comparing against a reference model: unequal A/B wins regardless of cascade values; for A=B, EQ-in=H produces EQ-out, GT-in=H with LT-in=L produces GT-out, LT-in=H with GT-in=L produces LT-out, all three cascade inputs LOW produces both GT and LT HIGH, and the remaining (H,H,L) case produces all LOW. This exhausts all table X cases and all cascade combinations.

**Implementation:** the model compares the four-bit A and B words first; cascade inputs are consulted only when A=B. For equal words, A_EQ_B_IN=H asserts equal; A_GT_B_IN=H with A_LT_B_IN=L asserts greater; A_LT_B_IN=H with A_GT_B_IN=L asserts less; all three cascade inputs LOW asserts both greater and less (the TI table's specified invalid-state row); A_GT_B_IN=A_LT_B_IN=H with A_EQ_B_IN=L asserts none. The test sweeps all 16×16 word pairs and all eight cascade states (2,048 vectors), so all table X cases and cascade combinations are checked against an independent integer/reference model.

## 74280 — audited and implemented

**TI source:** [SN74LS280 9-bit odd/even parity generator/checker](https://www.ti.com/lit/ds/symlink/sn74ls280.pdf), SDLS152 (December 1972, revised March 1988), page 1: DIP pin configuration, logic symbol and function table. SN74LS280 is offered in D or N package; library uses **DIP14 (N)**.

**DIP14 N top-view pin table (TI page 1):**

| Pin | Signal | Direction / behavior |
|---:|---|---|
| 1 | G | IN |
| 2 | H | IN |
| 3 | NC | no connection; no component port |
| 4 | I | IN |
| 5 | ΣEVEN | OUT, HIGH for an even number of HIGH inputs |
| 6 | ΣODD | OUT, HIGH for an odd number of HIGH inputs |
| 7 | GND | IN |
| 8 | A | IN |
| 9 | B | IN |
| 10 | C | IN |
| 11 | D | IN |
| 12 | E | IN |
| 13 | F | IN |
| 14 | VCC | IN |

The NC terminal at pin 3 is intentionally omitted from the ComponentDefinition ports, because it is not electrically connected.

**TI function table (page 1):**

| Number of HIGH inputs among A through I | ΣEVEN | ΣODD |
|---:|---|---|
| 0, 2, 4, 6, 8 | H | L |
| 1, 3, 5, 7, 9 | L | H |

H=HIGH, L=LOW. The outputs are complementary parity indications: ΣEVEN is HIGH exactly when the nine inputs contain an even number of HIGH values; ΣODD is HIGH exactly when the count is odd. No X/don't-care rows are specified.

**Regression plan:** exhaustively test all 512 assignments of A through I. Compare ΣEVEN and ΣODD against the independent reference Integer.bitCount(mask) % 2 == 0, and verify the outputs are complementary for every vector.
**Implementation:** ΣODD is the XOR of A through I; ΣEVEN is its complement. Pin 3 remains NC and is not modelled as a port. All 512 assignments are checked against parity-count reference and output complementarity.

## 7414 — audited and implemented (static Boolean approximation)

**TI source:** [SN7414 / SN74LS14 hex Schmitt-trigger inverter](https://www.ti.com/lit/ds/symlink/sn74ls14.pdf), SDLS049C (December 1983, revised November 2016). Page 3 (PDF page 3) gives the D/DB/N/NS 14-pin top-view drawing and pin-function table; page 13 (PDF page 13), Table 1, gives the inverter function table. SN7414/SN74LS14 is available in PDIP14; library uses **DIP14 (N)**.

**DIP14 N top-view pin table (TI page 3):**

| Pin | Signal | Direction |
|---:|---|---|
| 1 | 1A | IN |
| 2 | 1Y | OUT |
| 3 | 2A | IN |
| 4 | 2Y | OUT |
| 5 | 3A | IN |
| 6 | 3Y | OUT |
| 7 | GND | IN |
| 8 | 4Y | OUT |
| 9 | 4A | IN |
| 10 | 5Y | OUT |
| 11 | 5A | IN |
| 12 | 6Y | OUT |
| 13 | 6A | IN |
| 14 | VCC | IN |

**TI function table (page 13, Table 1):** each of the six channels has the same Boolean truth table.

| Input A | Output Y |
|---|---|
| H | L |
| L | H |

The six channels are independent. The TI overview identifies the Boolean function as Y = NOT A and separately explains that the Schmitt-trigger input has distinct positive-going and negative-going switching thresholds.

**Model limitation:** the digital simulator implements the static Boolean inverter truth table only. Schmitt-trigger threshold levels, hysteresis, input transition history, analog behavior, and noise immunity are not modelled. Do not interpret this component as an electrical/analog simulation of the input buffer.

**Regression plan:** test all 64 combinations of the six independent inputs A1 through A6, comparing each output Y1 through Y6 with its corresponding inverted input. Also verify the exact DIP14 N pin map.

**Implementation:** the six outputs are independent Boolean inversions: 1Y=!1A through 6Y=!6A. The ComponentDefinition retains the exact TI DIP14 pin numbers above. The description explicitly discloses that Schmitt-trigger thresholds and analog hysteresis are not modelled. Exhaustive simulation checks all 64 possible six-input vectors.
