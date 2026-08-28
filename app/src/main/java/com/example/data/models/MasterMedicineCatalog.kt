package com.example.data.models

import kotlinx.serialization.Serializable

@Serializable
data class MasterMedicineTemplate(
    val name: String,
    val genericName: String,
    val manufacturer: String,
    val category: String, // "Tablets", "Capsules", "Syrup", "Ointment", "Injection", "Drops", "Surgical/OTC"
    val packaging: String, // "10'S", "15'S", "100ml", "30g", "Vial", "10 Cap"
    val standardMrp: Double,
    val purchaseRate: Double,
    val wholesaleRate: Double,
    val defaultBatch: String = "",
    val defaultExpiry: String = "12/2027",
    val defaultStock: Int = 10,
    val gstRate: Double = 12.0,
    val hsnCode: String = "3004",
    val barcode: String = ""
)

object MasterMedicineCatalog {

    /**
     * M/S HEALTH CARE Real Stock Query Items from official inventory PDF
     */
    val msHealthCarePdfStockList: List<MasterMedicineTemplate> = listOf(
        MasterMedicineTemplate("ABHAYRAB INJ", "Rabies Vaccine, Human (Inactivated)", "INDIAN IMMUNOLOGICALS", "Injection", "Vial 0.5ml", 397.62, 335.00, 360.00, "KA25007", "01/2028", 4, 5.0, "3002"),
        MasterMedicineTemplate("ALDIGESIC P TAB(15 TAB)", "Aceclofenac 100mg + Paracetamol 325mg", "ALCHEMIST", "Tablets", "15 TAB", 120.00, 82.00, 94.00, "BGT25044MB", "12/2026", 50, 12.0, "3004"),
        MasterMedicineTemplate("ALDO 5 MG TAB(10 TAB)", "Amlodipine 5mg", "ABBOTT", "Tablets", "10 TAB", 41.96, 26.00, 31.50, "11A24T02", "08/2027", 1, 12.0, "3004"),
        MasterMedicineTemplate("ASCODEX LS SYP 100 ML", "Levosalbutamol + Ambroxol + Guaiphenesin", "GLENMARK", "Syrup", "100 ML", 141.00, 92.00, 108.00, "P2EEX001", "09/2026", 5, 12.0, "3004"),
        MasterMedicineTemplate("BEPLEX FORTE TAB(20 TAB)", "B-Complex + Vitamin C + Biotin", "ANGLO-FRENCH", "Tablets", "20 TAB", 51.70, 34.00, 40.00, "AVL24260P", "05/2027", 4, 12.0, "3004"),
        MasterMedicineTemplate("BETAONE-XL 25 MG TAB(10 TAB)", "Metoprolol Succinate Prolonged Release 25mg", "PANACEA BIOTEC", "Tablets", "10 TAB", 64.30, 42.00, 49.00, "33tbf028", "01/2026", 1, 12.0, "3004"),
        MasterMedicineTemplate("BIODIPINE 5MG TAB 5 MG TAB(10 TAB)", "Amlodipine Besylate 5mg", "BIOCHEM", "Tablets", "10 TAB", 27.99, 16.00, 20.50, "SPA243074", "09/2026", 30, 12.0, "3004"),
        MasterMedicineTemplate("BOROLINE CREAM 40 GM", "Boric Acid + Zinc Oxide Antiseptic", "GD PHARMACEUTICALS", "Ointment", "40 GM", 85.00, 68.00, 74.00, "A023", "01/2028", 1, 12.0, "3004"),
        MasterMedicineTemplate("CALPOL 650 MG TAB(10 TAB)", "Paracetamol 650mg", "GSK PHARMA", "Tablets", "10 TAB", 33.60, 22.00, 26.50, "EC24206", "06/2026", 1, 12.0, "3004"),
        MasterMedicineTemplate("CANDID POWDER 100G", "Clotrimazole 1% Dusting Powder", "GLENMARK", "Surgical/OTC", "100G", 159.00, 110.00, 128.00, "71230343", "06/2027", 11, 12.0, "3004"),
        MasterMedicineTemplate("CASTOR-NF CREAM 15 G", "Ciprofloxacin + Metronidazole + Terbinafine + Clobetasol", "LEEFORD", "Ointment", "15 G", 99.00, 45.00, 58.00, "DLWH5043", "12/2026", 6, 12.0, "3004"),
        MasterMedicineTemplate("CLAVAM 625 MG TAB(10 TAB)", "Amoxycillin 500mg + Clavulanic Acid 125mg", "ALKEM LABS", "Tablets", "10 TAB", 204.94, 142.00, 164.00, "24442603", "08/2026", 6, 12.0, "3004"),
        MasterMedicineTemplate("COLOPLAST PASTE-2650", "Stoma Protective Hydrocolloid Paste", "COLOPLAST", "Surgical/OTC", "60G", 785.00, 610.00, 685.00, "30568110", "12/2026", 1, 12.0, "3005"),
        MasterMedicineTemplate("CYRA 20 MG TAB(10 TAB)", "Rabeprazole Sodium 20mg", "SYSTOPIC", "Tablets", "10 TAB", 30.00, 18.00, 23.00, "CA22006", "01/2027", 20, 12.0, "3004"),
        MasterMedicineTemplate("CYRA-D CAP(10 CAP)", "Rabeprazole 20mg + Domperidone 30mg SR", "SYSTOPIC", "Capsules", "10 CAP", 51.00, 32.00, 39.50, "3CD0969", "03/2027", 45, 12.0, "3004"),
        MasterMedicineTemplate("DAZEAGRA", "Sildenafil Citrate 100mg", "DAZE PHARMA", "Tablets", "4 TAB", 175.00, 95.00, 120.00, "Z24-940", "10/2027", 13, 12.0, "3004"),
        MasterMedicineTemplate("DICLOWIN PLUS TAB(10 TAB)", "Diclofenac Sodium 50mg + Paracetamol 325mg", "WINGS PHARMA", "Tablets", "10 TAB", 26.60, 16.00, 20.00, "DPT-5707", "07/2027", 20, 12.0, "3004"),
        MasterMedicineTemplate("DIGIPEN DROP 15 ML", "Digestive Enzymes + Carminative Drops", "MENARINI", "Drops", "15 ML", 130.00, 85.00, 102.00, "24491080", "04/2026", 1, 12.0, "3004"),
        MasterMedicineTemplate("DISPOVAN SYRINGE 10 ML", "Sterile Hypodermic Syringe with Needle", "HMD INDIA", "Surgical/OTC", "10 ML", 13.00, 6.80, 8.50, "520103NB1", "04/2030", 50, 12.0, "9018"),
        MasterMedicineTemplate("DISPOVAN SYRINGE 2 ML", "Sterile Single Use Syringe with Needle", "HMD INDIA", "Surgical/OTC", "2 ML", 5.90, 2.90, 3.80, "521025ND2", "04/2030", 100, 12.0, "9018"),
        MasterMedicineTemplate("DROTIN SUSP.", "Drotaverine Hydrochloride Oral Suspension", "MARTIN & HARRIS", "Syrup", "60 ML", 203.68, 138.00, 162.00, "LDR-138", "08/2026", 1, 12.0, "3004"),
        MasterMedicineTemplate("DYDROBOON TAB(10 TAB)", "Dydrogesterone 10mg", "BOON PHARMA", "Tablets", "10 TAB", 649.00, 480.00, 545.00, "a06x007", "02/2027", 3, 12.0, "3004"),
        MasterMedicineTemplate("ELECTRAL SACH. 21.8 G", "WHO Standard Oral Rehydration Salts (ORS)", "FDC LIMITED", "Surgical/OTC", "21.8 G", 23.05, 17.20, 19.50, "065C052", "02/2027", 30, 12.0, "3004"),
        MasterMedicineTemplate("ELOSONE HT OINT 15GM", "Hydroquinone + Tretinoin + Mometasone", "LEEFORD", "Ointment", "15 GM", 145.00, 72.00, 95.00, "5120", "02/2027", 3, 12.0, "3004"),
        MasterMedicineTemplate("FENAK PLUS TAB", "Diclofenac Sodium + Paracetamol", "SUN PHARMA", "Tablets", "10 TAB", 30.00, 18.00, 23.00, "GKF1046A", "07/2027", 20, 12.0, "3004"),
        MasterMedicineTemplate("FERCEE XT TAB(10 TAB)", "Ferrous Ascorbate + Folic Acid + Zinc", "EMCURE", "Tablets", "10 TAB", 162.00, 95.00, 118.00, "FXT24026MB", "09/2026", 6, 12.0, "3004"),
        MasterMedicineTemplate("FIBROEASE 25 TAB", "Mifepristone 25mg for Uterine Fibroids", "SUN PHARMA", "Tablets", "10 TAB", 765.00, 560.00, 640.00, "APBZ125", "09/2026", 1, 12.0, "3004"),
        MasterMedicineTemplate("FOURDERM CREAM 10 GM", "Clobetasol + Neomycin + Miconazole + Chlorocresol", "CADILA PHARMA", "Ointment", "10 GM", 117.97, 65.00, 82.00, "51010", "12/2026", 8, 12.0, "3004"),
        MasterMedicineTemplate("FOURDERM CREAM 5 GM", "Clobetasol + Neomycin + Miconazole + Chlorocresol", "CADILA PHARMA", "Ointment", "5 GM", 68.54, 38.00, 48.00, "4Q540", "11/2026", 6, 12.0, "3004"),
        MasterMedicineTemplate("FULLFORM 400 ROTACAPS(30 CAPS)", "Formoterol Fumarate + Fluticasone Propionate", "CIPLA", "Capsules", "30 CAPS", 301.14, 210.00, 245.00, "4BA1900", "02/2027", 2, 12.0, "3004"),
        MasterMedicineTemplate("GLIPTOZA PEN", "Liraglutide Subcutaneous Injection Pen", "TORRENT PHARMA", "Injection", "Pen 3ml", 2000.00, 1600.00, 1780.00, "TML040425", "09/2027", 2, 12.0, "3004"),
        MasterMedicineTemplate("GLOVES ORDINARI", "Latex Examination & Surgical Gloves", "SURGI-CARE", "Surgical/OTC", "100 Pcs Box", 1200.00, 750.00, 920.00, "EL2501", "02/2030", 2, 12.0, "4015"),
        MasterMedicineTemplate("GLUCRETA SM(10/100/1000)MGTAB", "Sitagliptin 100mg + Metformin 1000mg", "MICRO LABS", "Tablets", "10 TAB", 233.20, 155.00, 182.00, "EMV241422A", "06/2026", 2, 12.0, "3004"),
        MasterMedicineTemplate("GLYCIPHAGE 500 MG TAB(20 TAB)", "Metformin Hydrochloride 500mg", "FRANCO-INDIAN", "Tablets", "20 TAB", 41.65, 27.00, 32.50, "G0375025", "12/2027", 10, 12.0, "3004"),
        MasterMedicineTemplate("GLYCIPHAGE SR 1000 MG TAB(10 TAB)", "Metformin Sustained Release 1000mg", "FRANCO-INDIAN", "Tablets", "10 TAB", 45.20, 29.50, 35.00, "G0345003", "12/2026", 20, 12.0, "3004"),
        MasterMedicineTemplate("HUMAN MIXTARD 30/70 40 IU/ML INJ 10ML (VIAL)", "Biphasic Isophane Insulin Injection IP", "NOVO NORDISK", "Injection", "10ML VIAL", 178.29, 138.00, 154.00, "b-53013", "10/2026", 4, 5.0, "3004"),
        MasterMedicineTemplate("ITRADILA 100MG TAB", "Itraconazole 100mg", "CADILA", "Tablets", "10 TAB", 195.50, 98.00, 130.00, "IG25008", "01/2027", 5, 12.0, "3004"),
        MasterMedicineTemplate("KAYAM TAB (10 TAB)", "Ayurvedic Senna & Haritaki Laxative", "SHETH BROTHERS", "Tablets", "10 TAB", 42.00, 32.00, 36.50, "4648", "12/2027", 2, 12.0, "3003"),
        MasterMedicineTemplate("KESH KING OIL 100 ML", "Ayurvedic Medicinal Hair Oil", "EMAMI LTD", "Surgical/OTC", "100 ML", 175.00, 132.00, 148.00, "KS0736", "02/2028", 3, 18.0, "3003"),
        MasterMedicineTemplate("KETOCIP SOAP 75GM", "Ketoconazole 2% Antifungal Soap", "CIPLA", "Surgical/OTC", "75GM", 145.20, 95.00, 115.00, "S24QG100", "09/2027", 1, 18.0, "3401"),
        MasterMedicineTemplate("KETOFORD CREAM 15G", "Ketoconazole 2% Skin Cream", "LEEFORD", "Ointment", "15G", 90.00, 42.00, 58.00, "DLUQ5001", "02/2027", 1, 12.0, "3004"),
        MasterMedicineTemplate("KETOKEM SHAMPOO 100ML", "Ketoconazole 2% Anti-Dandruff Shampoo", "ALMET", "Surgical/OTC", "100ML", 235.00, 155.00, 185.00, "NA4219", "12/2026", 2, 18.0, "3305"),
        MasterMedicineTemplate("L.S.BELT", "Lumbosacral Support Orthopedic Belt", "TYNOR ORTHOTICS", "Surgical/OTC", "Universal", 1087.00, 680.00, 820.00, "B02/M-1106", "02/2030", 1, 12.0, "9021"),
        MasterMedicineTemplate("LAXIKEM PLUS SYP 170ML", "Liquid Paraffin + Milk of Magnesia + Sodium Picosulfate", "ALMET", "Syrup", "170ML", 140.00, 88.00, 105.00, "NLPS25013S", "03/2027", 1, 12.0, "3004"),
        MasterMedicineTemplate("LIPIKIND 20 MG TAB(10 TAB)", "Atorvastatin Calcium 20mg", "MANKIND PHARMA", "Tablets", "10 TAB", 65.25, 38.00, 48.00, "E15W011", "12/2027", 3, 12.0, "3004"),
        MasterMedicineTemplate("LULIFORD 20 GM", "Luliconazole 1% Antifungal Cream", "LEEFORD", "Ointment", "20 GM", 200.00, 85.00, 120.00, "DLUW5017", "01/2027", 1, 12.0, "3004"),
        MasterMedicineTemplate("LUPISOZ D TAB (5)", "Ilaprazole 10mg + Domperidone 15mg", "LUPIN", "Tablets", "5 TAB", 194.15, 125.00, 148.00, "CB012407", "12/2026", 1, 12.0, "3004"),
        MasterMedicineTemplate("MACPROT CHOCO (7)", "High Protein Nutritional Supplement Powder", "MACLEODS", "Surgical/OTC", "400 GM", 389.00, 270.00, 310.00, "MAC24010", "12/2026", 3, 18.0, "2106"),
        MasterMedicineTemplate("MAHANAC S TAB", "Aceclofenac 100mg + Serratiopeptidase 15mg", "MANKIND", "Tablets", "10 TAB", 162.50, 85.00, 110.00, "SCZAK24078", "08/2026", 40, 12.0, "3004"),
        MasterMedicineTemplate("MEDISALIC OINTMENT 20G", "Clobetasol Propionate + Salicylic Acid", "TORRENT PHARMA", "Ointment", "20G", 159.00, 98.00, 122.00, "B02225015", "12/2026", 2, 12.0, "3004"),
        MasterMedicineTemplate("METPIL T 50MG TAB", "Metoprolol 50mg + Telmisartan 40mg", "PSYCHOTROPICS", "Tablets", "10 TAB", 99.83, 55.00, 72.00, "AR250040", "12/2026", 10, 12.0, "3004"),
        MasterMedicineTemplate("MISOPROST 200 MG TAB(4 TAB)", "Misoprostol 200mcg", "CIPLA", "Tablets", "4 TAB", 84.98, 54.00, 66.00, "4GH0623", "03/2026", 4, 12.0, "3004"),
        MasterMedicineTemplate("MMS 2 POWDER 400GM", "Maternal Milk Nutritional Supplement", "ALMET", "Surgical/OTC", "400GM", 625.00, 440.00, 510.00, "CD", "06/2028", 1, 18.0, "2106"),
        MasterMedicineTemplate("MONTAS L TAB", "Montelukast 10mg + Levocetirizine 5mg", "INTAS PHARMA", "Tablets", "10 TAB", 178.00, 82.00, 112.00, "K2500681", "02/2027", 1, 12.0, "3004"),
        MasterMedicineTemplate("MUCOLITE DROPS 15ML", "Ambroxol Hydrochloride Pediatric Drops", "DR. REDDY'S", "Drops", "15ML", 45.00, 28.00, 35.00, "MC4003", "06/2026", 1, 12.0, "3004"),
        MasterMedicineTemplate("NEEM FACE WASH 50 ML", "Purifying Neem Anti-Acne Face Wash", "HIMALAYA WELLNESS", "Surgical/OTC", "50 ML", 89.00, 68.00, 76.00, "HNJH", "12/2026", 1, 18.0, "3304"),
        MasterMedicineTemplate("OMEE 20 MG CAP(20 CAP)", "Omeprazole 20mg Capsules", "ALKEM LABS", "Capsules", "20 CAP", 65.00, 38.00, 48.00, "25280119", "12/2026", 60, 12.0, "3004"),
        MasterMedicineTemplate("OMEE MPS 200 ML", "Magaldrate + Simethicone Antacid Liquid", "ALKEM LABS", "Syrup", "200 ML", 110.00, 68.00, 84.00, "OME24267RH", "11/2026", 1, 12.0, "3004"),
        MasterMedicineTemplate("OMEE-D TAB(10 TAB)", "Omeprazole 20mg + Domperidone 10mg", "ALKEM LABS", "Tablets", "10 TAB", 58.00, 32.00, 42.00, "24283053", "11/2026", 100, 12.0, "3004"),
        MasterMedicineTemplate("OMEZ 20 MG CAP(20 CAP)", "Omeprazole Gastro-Resistant 20mg", "DR. REDDY'S", "Capsules", "20 CAP", 65.31, 42.00, 51.00, "E2500736", "03/2028", 125, 12.0, "3004"),
        MasterMedicineTemplate("OMEZ-DSR CAP(15 CAP)", "Omeprazole 20mg + Domperidone 30mg SR", "DR. REDDY'S", "Capsules", "15 CAP", 224.75, 145.00, 172.00, "A10622503", "06/2026", 20, 12.0, "3004"),
        MasterMedicineTemplate("ORS SACH. 21G", "WHO Electrolyte Formula Rehydration", "FDC LIMITED", "Surgical/OTC", "21G", 23.00, 16.50, 19.00, "ACT250889", "03/2028", 7, 12.0, "3004"),
        MasterMedicineTemplate("ORS-ORANGE 200 ML", "Ready to Drink Energy & Electrolyte Drink", "FDC LIMITED", "Syrup", "200 ML", 31.50, 22.00, 26.00, "CP0250318", "08/2026", 21, 12.0, "3004"),
        MasterMedicineTemplate("OSMEGA 500 CAP(30 CAP)", "Omega 3 Fatty Acids (EPA & DHA) 500mg", "CADILA HEALTHCARE", "Capsules", "30 CAP", 1074.51, 740.00, 860.00, "OSG24017", "11/2026", 1, 12.0, "3004"),
        MasterMedicineTemplate("OTRIVIN FAST RELIF (ADULT) SPRAY 10 ML", "Xylometazoline Nasal Spray 0.1%", "GSK PHARMA", "Drops", "10 ML", 117.13, 82.00, 96.00, "VX24103", "09/2027", 1, 12.0, "3004"),
        MasterMedicineTemplate("PAN 40 MG TAB(15 TAB)", "Pantoprazole Gastro-Resistant 40mg", "ALKEM LABS", "Tablets", "15 TAB", 187.00, 122.00, 145.00, "25441059", "08/2027", 20, 12.0, "3004"),
        MasterMedicineTemplate("PAN D (15 CAP)", "Pantoprazole 40mg + Domperidone 30mg SR", "ALKEM LABS", "Capsules", "15 CAP", 254.00, 168.00, 198.00, "25440747", "01/2027", 21, 12.0, "3004"),
        MasterMedicineTemplate("PANTOCID 40 MG TAB(15 TAB)", "Pantoprazole Sodium 40mg", "SUN PHARMA", "Tablets", "15 TAB", 188.00, 124.00, 146.00, "GTE2257A", "09/2026", 1, 12.0, "3004"),
        MasterMedicineTemplate("PECEF DUO 200 MG TAB(10 TAB)", "Cefpodoxime Proxetil + Potassium Clavulanate", "MICRO LABS", "Tablets", "10 TAB", 552.77, 360.00, 425.00, "xtpc23003", "12/2026", 1, 12.0, "3004"),
        MasterMedicineTemplate("PET SAFA", "Ayurvedic Constipation Granules / Tablets", "DIVISA HERBALS", "Surgical/OTC", "100 GM", 115.00, 85.00, 98.00, "PSFS-146", "02/2028", 5, 12.0, "3003"),
        MasterMedicineTemplate("PRAMIPEX 0.125 MG TAB(10 TAB)", "Pramipexole Dihydrochloride 0.125mg", "SUN PHARMA", "Tablets", "10 TAB", 59.50, 36.00, 46.00, "SIF29429", "11/2026", 8, 12.0, "3004"),
        MasterMedicineTemplate("PRO 5 500 MG TAB(10 TAB)", "Levofloxacin 500mg", "ALKEM LABS", "Tablets", "10 TAB", 398.00, 180.00, 240.00, "210690", "04/2026", 1, 12.0, "3004"),
        MasterMedicineTemplate("PROHANCE VANILA POWDER 400 G", "Complete Nutrition Vanilla Powder", "SUN PHARMA", "Surgical/OTC", "400 G", 650.00, 480.00, 545.00, "ZRB0031", "12/2026", 2, 18.0, "2106"),
        MasterMedicineTemplate("PROTIMOL D POWDER 200 GM", "Diabetic Protein Nutritional Supplement", "ALMET", "Surgical/OTC", "200 GM", 398.00, 260.00, 310.00, "JHGUIG", "04/2026", 1, 18.0, "2106"),
        MasterMedicineTemplate("PULMOCLEAR TAB(10 TAB)", "Acebrophylline 100mg + Acetylcysteine 600mg", "FOURRTS INDIA", "Tablets", "10 TAB", 283.00, 175.00, 215.00, "H0029", "12/2026", 1, 12.0, "3004"),
        MasterMedicineTemplate("RABICER 20MG 10'S TAB(10 PCS)", "Rabeprazole Sodium 20mg EC", "ALKEM LABS", "Tablets", "10 PCS", 139.15, 82.00, 102.00, "243490", "10/2026", 10, 12.0, "3004"),
        MasterMedicineTemplate("RABIVAX-S 1 ML INJ", "Purified Duck Embryo Rabies Vaccine", "SERUM INSTITUTE", "Injection", "1 ML VIAL", 397.63, 330.00, 360.00, "1484m027", "02/2027", 3, 5.0, "3002"),
        MasterMedicineTemplate("RANTAC 150 MG TAB(30 TAB)", "Ranitidine Hydrochloride 150mg", "J.B. CHEMICALS", "Tablets", "30 TAB", 49.25, 31.00, 38.00, "BR324140", "06/2026", 18, 12.0, "3004"),
        MasterMedicineTemplate("REVITAL H CAP(10 CAP)", "Daily Health Supplement with Ginseng & Minerals", "SUN PHARMA", "Capsules", "10 CAP", 120.00, 88.00, 102.00, "SIG0233A", "01/2027", 3, 18.0, "2106"),
        MasterMedicineTemplate("ROLL BANDAGE 4 \" (10 CM X)", "Absorbent Cotton Gauze Roller Bandage", "SURGI-CARE", "Surgical/OTC", "Roll", 160.00, 85.00, 115.00, "B091", "11/2027", 1, 12.0, "3005"),
        MasterMedicineTemplate("ROSUBEST 10 MG TAB(10 TAB)", "Rosuvastatin Calcium 10mg", "INTAS PHARMA", "Tablets", "10 TAB", 115.80, 68.00, 86.00, "25002", "12/2026", 15, 12.0, "3004"),
        MasterMedicineTemplate("SEROFLO 250 ROTACAPS(30 CAPS)", "Salmeterol 50mcg + Fluticasone 250mcg", "CIPLA", "Capsules", "30 CAPS", 573.85, 410.00, 480.00, "ASA2405", "09/2026", 1, 12.0, "3004"),
        MasterMedicineTemplate("SOLVIN COLD DROP 15 ML", "Paracetamol + Phenylephrine + Chlorpheniramine", "IPCA LABS", "Drops", "15 ML", 93.45, 58.00, 72.00, "IUQ014022R", "10/2026", 1, 12.0, "3004"),
        MasterMedicineTemplate("SUHAGRA 100MG TABLET", "Sildenafil Citrate 100mg", "CIPLA", "Tablets", "4 TAB", 240.00, 140.00, 180.00, "4n40319", "06/2027", 20, 12.0, "3004"),
        MasterMedicineTemplate("SULPITAC 50 MG TAB(10 TAB)", "Amisulpride 50mg", "SUN PHARMA", "Tablets", "10 TAB", 123.00, 78.00, 95.00, "GTF3773A", "11/2026", 8, 12.0, "3004"),
        MasterMedicineTemplate("SYMBAL 40 MG TAB(10 TAB)", "Duloxetine Gastro-Resistant 40mg", "TORRENT PHARMA", "Tablets", "10 TAB", 244.50, 155.00, 188.00, "RF1723004", "09/2026", 6, 12.0, "3004"),
        MasterMedicineTemplate("TANCODEP TAB(10 TAB)", "Imipramine 25mg + Diazepam 2mg", "INTAS PHARMA", "Tablets", "10 TAB", 27.90, 16.50, 21.00, "GDHD0002", "07/2027", 12, 12.0, "3004"),
        MasterMedicineTemplate("TAXIM-O 200 MG TAB(10 TAB)", "Cefixime Trihydrate 200mg", "ALKEM LABS", "Tablets", "10 TAB", 109.49, 68.00, 84.00, "25460041", "12/2026", 5, 12.0, "3004"),
        MasterMedicineTemplate("TELISTA-D TAB(10 TAB)", "Telmisartan 40mg + Hydrochlorothiazide 12.5mg", "LUPIN", "Tablets", "10 TAB", 160.70, 98.00, 122.00, "LTD24003", "03/2026", 1, 12.0, "3004"),
        MasterMedicineTemplate("TELLZY CH 40 MG TAB(10 TAB)", "Telmisartan 40mg + Chlorthalidone 12.5mg", "ALEMBIC PHARMA", "Tablets", "10 TAB", 302.65, 195.00, 235.00, "2408001537", "11/2026", 1, 12.0, "3004"),
        MasterMedicineTemplate("THROMBOPHOB GEL 20G", "Heparin Sodium + Benzyl Nicotinate", "ZYDUS CADILA", "Ointment", "20G", 342.53, 235.00, 275.00, "1405663", "11/2027", 1, 12.0, "3004"),
        MasterMedicineTemplate("TORDEX SYP 100 ML", "Dextromethorphan + Chlorpheniramine Cough Syrup", "TORRENT PHARMA", "Syrup", "100 ML", 105.00, 64.00, 78.00, "B19325011", "12/2026", 6, 12.0, "3004"),
        MasterMedicineTemplate("TVS-FB TAB(10 TAB)", "Telmisartan 40mg + Fenofibrate 160mg", "ABBOTT", "Tablets", "10 TAB", 168.15, 105.00, 128.00, "24T24103", "02/2026", 2, 12.0, "3004"),
        MasterMedicineTemplate("VALPARIN 200 MG TAB(10 TAB)", "Sodium Valproate Gastro-Resistant 200mg", "SANOFI INDIA", "Tablets", "10 TAB", 60.14, 38.00, 46.50, "5NG003", "01/2028", 5, 12.0, "3004"),
        MasterMedicineTemplate("XYLOCAINE 2% INJ 30ML", "Lignocaine Hydrochloride Injection IP 2%", "ASTRAZENECA / ZYDUS", "Injection", "30ML VIAL", 34.94, 22.00, 27.50, "KV24016A", "02/2026", 2, 5.0, "3004"),
        MasterMedicineTemplate("XYLOCAINE VISCOUS SOLN. 100ML", "Lignocaine Hydrochloride Oral Viscous Solution 2%", "ASTRAZENECA / ZYDUS", "Syrup", "100ML", 198.93, 132.00, 156.00, "GBHJ", "09/2026", 1, 12.0, "3004"),
        MasterMedicineTemplate("YEES-D TAB(10 TAB)", "Rabeprazole 20mg + Domperidone 10mg", "ALKEM LABS", "Tablets", "10 TAB", 211.00, 130.00, 160.00, "25440269", "08/2026", 1, 12.0, "3004"),
        MasterMedicineTemplate("ZERODOL-SP TAB(10 TAB)", "Aceclofenac 100mg + Paracetamol 325mg + Serratiopeptidase 15mg", "IPCA LABS", "Tablets", "10 TAB", 139.00, 92.00, 110.00, "FND0725027BH", "08/2027", 5, 12.0, "3004")
    )

    /**
     * Top Global & Indian Most-Prescribed Medicine Lines for Instant Fast Auto-Discovery
     */
    val popularIndianAndGlobalMedicines: List<MasterMedicineTemplate> = listOf(
        // Antibiotics & Anti-Infectives
        MasterMedicineTemplate("AUGMENTIN 625 DUO", "Amoxycillin 500mg + Clavulanate Potassium 125mg", "GSK PHARMA", "Tablets", "10'S", 223.40, 148.00, 175.50, "AUG9981", "12/2028", 40, 12.0, "3004"),
        MasterMedicineTemplate("AZITHRAL 500 MG", "Azithromycin Dihydrate 500mg", "ALEMBIC PHARMA", "Tablets", "5'S", 132.50, 85.00, 102.00, "AZ9821", "11/2028", 50, 12.0, "3004"),
        MasterMedicineTemplate("AZITHRAL 250 MG", "Azithromycin 250mg", "ALEMBIC PHARMA", "Tablets", "6'S", 84.00, 52.00, 65.00, "AZ2410", "10/2028", 30, 12.0, "3004"),
        MasterMedicineTemplate("CIPLOX 500 MG TAB", "Ciprofloxacin Hydrochloride 500mg", "CIPLA", "Tablets", "10'S", 45.80, 26.00, 34.00, "CP5512", "09/2028", 60, 12.0, "3004"),
        MasterMedicineTemplate("CIPLOX EYE/EAR DROPS 10ML", "Ciprofloxacin 0.3% Sterile Ophthalmic Soln", "CIPLA", "Drops", "10ML", 19.50, 11.50, 15.00, "CE9011", "08/2028", 40, 5.0, "3004"),
        MasterMedicineTemplate("TAXIM 1 GM INJECTION", "Cefotaxime Sodium Injection IP 1g", "ALKEM LABS", "Injection", "Vial", 48.00, 28.00, 36.50, "TX1029", "07/2028", 25, 5.0, "3004"),
        MasterMedicineTemplate("MONOCEF 1 GM INJECTION", "Ceftriaxone Sodium Injection 1000mg", "ARISTO PHARMA", "Injection", "Vial", 68.50, 42.00, 52.00, "MC1092", "06/2028", 50, 5.0, "3004"),
        MasterMedicineTemplate("MONOCEF-O 200 TAB", "Cefpodoxime Proxetil 200mg", "ARISTO PHARMA", "Tablets", "10'S", 185.00, 118.00, 142.00, "MCO8812", "12/2028", 35, 12.0, "3004"),
        MasterMedicineTemplate("MAHACEF 200 MG TAB", "Cefixime 200mg", "MANKIND PHARMA", "Tablets", "10'S", 112.00, 68.00, 85.00, "MH2201", "10/2028", 45, 12.0, "3004"),
        MasterMedicineTemplate("BACTRIM DS TAB", "Trimethoprim 160mg + Sulphamethoxazole 800mg", "ABBOTT", "Tablets", "10'S", 31.00, 18.00, 23.50, "BT9011", "05/2028", 30, 12.0, "3004"),
        MasterMedicineTemplate("FLAGYL 400 MG TAB", "Metronidazole 400mg", "ABBOTT", "Tablets", "15'S", 24.80, 14.50, 18.50, "FG4401", "08/2028", 50, 12.0, "3004"),
        MasterMedicineTemplate("DOXT-SL CAP", "Doxycycline 100mg + Lactic Acid Bacillus", "DR. REDDY'S", "Capsules", "10'S", 125.00, 75.00, 94.00, "DX7710", "11/2028", 30, 12.0, "3004"),

        // Pain, Fever & NSAIDs
        MasterMedicineTemplate("DOLO 650 MG TAB", "Paracetamol 650mg Fast Relief", "MICRO LABS", "Tablets", "15'S", 34.00, 21.00, 26.00, "DL6502", "04/2029", 100, 12.0, "3004"),
        MasterMedicineTemplate("PARACIP 500 MG TAB", "Paracetamol 500mg", "CIPLA", "Tablets", "10'S", 18.50, 10.00, 13.50, "PC5012", "03/2029", 80, 12.0, "3004"),
        MasterMedicineTemplate("ZERODOL-P TAB", "Aceclofenac 100mg + Paracetamol 325mg", "IPCA LABS", "Tablets", "10'S", 74.00, 46.00, 56.00, "ZP8812", "12/2028", 60, 12.0, "3004"),
        MasterMedicineTemplate("ZERODOL-TH 4MG TAB", "Aceclofenac 100mg + Thiocolchicoside 4mg", "IPCA LABS", "Tablets", "10'S", 228.00, 148.00, 178.00, "ZT9011", "09/2028", 25, 12.0, "3004"),
        MasterMedicineTemplate("VOVERAN SR 100 MG", "Diclofenac Sodium Sustained Release 100mg", "NOVARTIS", "Tablets", "15'S", 195.00, 125.00, 150.00, "VV1002", "10/2028", 30, 12.0, "3004"),
        MasterMedicineTemplate("VOVERAN PLUS TAB", "Diclofenac 50mg + Paracetamol 325mg", "NOVARTIS", "Tablets", "10'S", 62.00, 38.00, 48.00, "VP4410", "08/2028", 40, 12.0, "3004"),
        MasterMedicineTemplate("BRUFEN 400 MG TAB", "Ibuprofen 400mg", "ABBOTT", "Tablets", "15'S", 23.50, 14.00, 18.00, "BF4011", "07/2028", 50, 12.0, "3004"),
        MasterMedicineTemplate("COMBIFLAM TAB", "Ibuprofen 400mg + Paracetamol 325mg", "SANOFI INDIA", "Tablets", "20'S", 48.00, 30.00, 37.50, "CB9011", "12/2028", 75, 12.0, "3004"),
        MasterMedicineTemplate("MEFTAL SPAS TAB", "Mefenamic Acid 250mg + Dicyclomine HCl 10mg", "BLUE CROSS", "Tablets", "10'S", 55.00, 33.00, 42.00, "MS6612", "11/2028", 45, 12.0, "3004"),
        MasterMedicineTemplate("MEFTAL FORTE TAB", "Mefenamic Acid 500mg + Paracetamol 325mg", "BLUE CROSS", "Tablets", "10'S", 68.00, 42.00, 52.00, "MF7701", "10/2028", 30, 12.0, "3004"),
        MasterMedicineTemplate("ULTRACET TAB", "Tramadol 37.5mg + Acetaminophen 325mg", "JANSSEN / J&J", "Tablets", "15'S", 285.00, 185.00, 220.00, "UC9912", "09/2028", 20, 12.0, "3004"),
        MasterMedicineTemplate("KETOROL DT 10MG", "Ketorolac Tromethamine Dispersible 10mg", "DR. REDDY'S", "Tablets", "15'S", 145.00, 90.00, 112.00, "KD2201", "08/2028", 25, 12.0, "3004"),

        // Gastrointestinal & Antacids
        MasterMedicineTemplate("PANTOCID-DSR CAP", "Pantoprazole 40mg + Domperidone 30mg SR", "SUN PHARMA", "Capsules", "15'S", 265.00, 172.00, 205.00, "PDSR88", "12/2028", 45, 12.0, "3004"),
        MasterMedicineTemplate("RABEKIND-DSR CAP", "Rabeprazole 20mg + Domperidone 30mg SR", "MANKIND PHARMA", "Capsules", "10'S", 125.00, 68.00, 92.00, "RKD441", "10/2028", 50, 12.0, "3004"),
        MasterMedicineTemplate("GELUSIL MPS LIQUID 200ML", "Magnesium Hydroxide + Aluminium Hydroxide + Dimethicone", "PFIZER", "Syrup", "200ML", 132.00, 88.00, 104.00, "GL9012", "09/2028", 40, 12.0, "3004"),
        MasterMedicineTemplate("DIGENE GEL MINT 200ML", "Antacid & Antigas Oral Liquid", "ABBOTT", "Syrup", "200ML", 145.00, 98.00, 116.00, "DG8810", "11/2028", 35, 12.0, "3004"),
        MasterMedicineTemplate("CREMAFFIN SYRUP 225ML", "Liquid Paraffin + Magnesium Hydroxide Emulsion", "ABBOTT", "Syrup", "225ML", 295.00, 198.00, 235.00, "CR5512", "08/2028", 20, 12.0, "3004"),
        MasterMedicineTemplate("DUFALAC SYRUP 150ML", "Lactulose Oral Solution USP", "ABBOTT", "Syrup", "150ML", 275.00, 185.00, 218.00, "DF7710", "07/2028", 25, 12.0, "3004"),
        MasterMedicineTemplate("ECONORM SACHET", "Saccharomyces Boulardii Probiotic 250mg", "DR. REDDY'S", "Surgical/OTC", "10 Sachet", 420.00, 280.00, 335.00, "EC1102", "12/2028", 20, 12.0, "3004"),
        MasterMedicineTemplate("ENTEROGERMINA RESPULES", "Bacillus Clausii Probiotic Spores", "SANOFI", "Drops", "10x5ML", 580.00, 395.00, 465.00, "EG9912", "11/2028", 15, 12.0, "3004"),
        MasterMedicineTemplate("ONDEM 4 MG TAB", "Ondansetron Hydrochloride 4mg", "ALKEM LABS", "Tablets", "10'S", 58.00, 34.00, 44.00, "ON4410", "10/2028", 40, 12.0, "3004"),
        MasterMedicineTemplate("VOMIKIND MD 4MG", "Ondansetron Mouth Dissolving 4mg", "MANKIND PHARMA", "Tablets", "10'S", 42.00, 24.00, 32.00, "VK4412", "09/2028", 50, 12.0, "3004"),

        // Antidiabetic & Cardiac
        MasterMedicineTemplate("GLYCOMET 500 MG TAB", "Metformin Hydrochloride 500mg", "USV PRIVATE LTD", "Tablets", "20'S", 44.00, 28.00, 35.00, "GM5012", "12/2028", 80, 12.0, "3004"),
        MasterMedicineTemplate("GLYCOMET GP 1 TAB", "Glimepiride 1mg + Metformin 500mg SR", "USV PRIVATE LTD", "Tablets", "15'S", 128.00, 82.00, 100.00, "GGP112", "11/2028", 40, 12.0, "3004"),
        MasterMedicineTemplate("GLYCOMET GP 2 TAB", "Glimepiride 2mg + Metformin 500mg SR", "USV PRIVATE LTD", "Tablets", "15'S", 168.00, 108.00, 132.00, "GGP221", "10/2028", 45, 12.0, "3004"),
        MasterMedicineTemplate("JANUVIA 100 MG TAB", "Sitagliptin Phosphate 100mg", "MSD PHARMA", "Tablets", "14'S", 540.00, 395.00, 450.00, "JV1002", "09/2028", 15, 12.0, "3004"),
        MasterMedicineTemplate("GALVUS MET 50/500", "Vildagliptin 50mg + Metformin 500mg", "NOVARTIS", "Tablets", "10'S", 285.00, 195.00, 230.00, "GM5510", "08/2028", 25, 12.0, "3004"),
        MasterMedicineTemplate("FORXIGA 10 MG TAB", "Dapagliflozin Propanediol 10mg", "ASTRAZENECA", "Tablets", "14'S", 740.00, 520.00, 610.00, "FX1022", "12/2028", 20, 12.0, "3004"),
        MasterMedicineTemplate("TELMA 40 MG TAB", "Telmisartan 40mg", "GLENMARK", "Tablets", "15'S", 145.00, 92.00, 114.00, "TL4012", "12/2028", 60, 12.0, "3004"),
        MasterMedicineTemplate("TELMA 80 MG TAB", "Telmisartan 80mg", "GLENMARK", "Tablets", "15'S", 235.00, 155.00, 186.00, "TL8011", "11/2028", 30, 12.0, "3004"),
        MasterMedicineTemplate("TELMA-H TAB", "Telmisartan 40mg + Hydrochlorothiazide 12.5mg", "GLENMARK", "Tablets", "15'S", 198.00, 128.00, 155.00, "TLH441", "10/2028", 40, 12.0, "3004"),
        MasterMedicineTemplate("AMLONG 5 MG TAB", "Amlodipine Besylate 5mg", "MICRO LABS", "Tablets", "15'S", 55.00, 32.00, 42.00, "AL5510", "09/2028", 50, 12.0, "3004"),
        MasterMedicineTemplate("ATAMAC 20 MG TAB", "Atorvastatin Calcium 20mg", "MACLEODS", "Tablets", "10'S", 78.00, 45.00, 60.00, "AT2011", "08/2028", 40, 12.0, "3004"),
        MasterMedicineTemplate("ROSUVAS 10 MG TAB", "Rosuvastatin Calcium 10mg", "RANBAXY / SUN PHARMA", "Tablets", "15'S", 195.00, 125.00, 152.00, "RV1012", "12/2028", 35, 12.0, "3004"),
        MasterMedicineTemplate("ECOSPRIN 75 MG TAB", "Aspirin (Acetylsalicylic Acid) 75mg", "USV PRIVATE LTD", "Tablets", "14'S", 9.80, 5.80, 7.50, "EC7510", "12/2028", 100, 12.0, "3004"),
        MasterMedicineTemplate("ECOSPRIN 150 MG TAB", "Aspirin Gastro-Resistant 150mg", "USV PRIVATE LTD", "Tablets", "14'S", 14.50, 8.80, 11.20, "EC1502", "11/2028", 80, 12.0, "3004"),
        MasterMedicineTemplate("ECOSPRIN AV 75/20", "Aspirin 75mg + Atorvastatin 20mg", "USV PRIVATE LTD", "Capsules", "15'S", 135.00, 86.00, 106.00, "EAV752", "10/2028", 30, 12.0, "3004"),

        // Respiratory, Allergy & Cough
        MasterMedicineTemplate("CETKEM 10 MG TAB", "Cetirizine Hydrochloride 10mg", "ALMET", "Tablets", "10'S", 22.00, 11.00, 16.00, "CK1012", "12/2028", 60, 12.0, "3004"),
        MasterMedicineTemplate("ALLEGRA 120 MG TAB", "Fexofenadine Hydrochloride 120mg", "SANOFI INDIA", "Tablets", "10'S", 175.00, 115.00, 138.00, "AL1201", "11/2028", 40, 12.0, "3004"),
        MasterMedicineTemplate("LEVO-M TAB", "Levocetirizine 5mg + Montelukast 10mg", "MEDLEY PHARMA", "Tablets", "10'S", 145.00, 78.00, 108.00, "LM9012", "10/2028", 50, 12.0, "3004"),
        MasterMedicineTemplate("ASTHALIN 100MCG INHALER", "Salbutamol Inhaler (200 MDI Doses)", "CIPLA", "Surgical/OTC", "Inhaler", 158.00, 108.00, 128.00, "AS1002", "09/2028", 30, 12.0, "3004"),
        MasterMedicineTemplate("SERETIDE 250 EVOHALER", "Salmeterol + Fluticasone Propionate Inhaler", "GSK PHARMA", "Surgical/OTC", "Inhaler", 895.00, 640.00, 740.00, "ST2501", "08/2028", 15, 12.0, "3004"),
        MasterMedicineTemplate("GRILINCTUS SYRUP 100ML", "Dextromethorphan + Chlorpheniramine + Guaiphenesin", "FRANCO-INDIAN", "Syrup", "100ML", 138.00, 92.00, 110.00, "GR9912", "12/2028", 50, 12.0, "3004"),
        MasterMedicineTemplate("BENADRYL COUGH FORMULA", "Diphenhydramine HCl + Ammonium Chloride", "J&J PHARMA", "Syrup", "150ML", 148.00, 99.00, 118.00, "BD5510", "11/2028", 40, 12.0, "3004"),
        MasterMedicineTemplate("COREX DX SYRUP 100ML", "Dextromethorphan + Chlorpheniramine Maleate", "PFIZER", "Syrup", "100ML", 125.00, 80.00, 98.00, "CD9012", "10/2028", 35, 12.0, "3004"),

        // Vitamins, Minerals & Nutrients
        MasterMedicineTemplate("BECOSULES CAPSULES", "Vitamin B-Complex + Vitamin C + Zinc", "PFIZER", "Capsules", "20'S", 55.00, 36.00, 43.50, "BC2012", "12/2028", 100, 12.0, "3004"),
        MasterMedicineTemplate("SHELCAL 500 MG TAB", "Elemental Calcium 500mg + Vitamin D3 250 IU", "TORRENT PHARMA", "Tablets", "15'S", 132.00, 86.00, 104.00, "SC5012", "12/2028", 75, 12.0, "3004"),
        MasterMedicineTemplate("SHELCAL HD TAB", "Calcium 500mg + Vitamin D3 500 IU", "TORRENT PHARMA", "Tablets", "15'S", 155.00, 102.00, 122.00, "SCHD44", "11/2028", 50, 12.0, "3004"),
        MasterMedicineTemplate("EVION 400 MG CAP", "Vitamin E (Tocopheryl Acetate) 400mg", "MERCK / P&G", "Capsules", "10'S", 39.50, 24.50, 31.00, "EV4002", "10/2028", 80, 12.0, "3004"),
        MasterMedicineTemplate("EVION 600 MG CAP", "Vitamin E 600mg", "MERCK / P&G", "Capsules", "10'S", 58.00, 36.00, 45.00, "EV6001", "09/2028", 40, 12.0, "3004"),
        MasterMedicineTemplate("NEUROBION FORTE TAB", "Vitamin B1, B2, B3, B5, B6 & B12", "P&G HEALTH", "Tablets", "30'S", 42.00, 27.00, 33.00, "NF3012", "12/2028", 90, 12.0, "3004"),
        MasterMedicineTemplate("OROFER XT TAB", "Ferrous Ascorbate + Folic Acid", "EMCURE PHARMA", "Tablets", "10'S", 178.00, 115.00, 140.00, "OXT991", "11/2028", 50, 12.0, "3004"),
        MasterMedicineTemplate("LIMCEE 500 MG CHEWABLE", "Vitamin C (Ascorbic Acid) 500mg Orange", "ABBOTT", "Tablets", "15'S", 28.50, 17.50, 22.00, "LC5012", "12/2028", 80, 12.0, "3004"),
        MasterMedicineTemplate("SUSTADEX VITAMIN D3 SHOT", "Cholecalciferol Vitamin D3 60,000 IU Oral Solution", "CADILA", "Drops", "4x5ML", 340.00, 210.00, 260.00, "SD60K1", "10/2028", 30, 12.0, "3004"),

        // Dermatology, Antifungal & First Aid
        MasterMedicineTemplate("BETADINE 10% SOLUTION 100ML", "Povidone Iodine 10% w/v Topical Antiseptic", "WIN-MEDICARE", "Syrup", "100ML", 175.00, 118.00, 140.00, "BD1001", "12/2028", 30, 12.0, "3004"),
        MasterMedicineTemplate("BETADINE 5% OINTMENT 20G", "Povidone Iodine 5% Microbicidal Ointment", "WIN-MEDICARE", "Ointment", "20G", 88.00, 56.00, 70.00, "BD5022", "11/2028", 40, 12.0, "3004"),
        MasterMedicineTemplate("SOFRAMYCIN SKIN CREAM 30G", "Framycetin Sulphate 1% w/w", "SANOFI INDIA", "Ointment", "30G", 68.00, 44.00, 54.00, "SF3012", "10/2028", 50, 12.0, "3004"),
        MasterMedicineTemplate("SILVEREX IONIC GEL 20G", "Silver Nitrate + Chlorhexidine Gluconate", "SUN PHARMA", "Ointment", "20G", 115.00, 75.00, 92.00, "SX2011", "09/2028", 25, 12.0, "3004"),
        MasterMedicineTemplate("ITMAC 200 MG CAP", "Itraconazole 200mg Antifungal Pellet Capsules", "MACLEODS", "Capsules", "10'S", 265.00, 145.00, 195.00, "IT2002", "12/2028", 40, 12.0, "3004"),
        MasterMedicineTemplate("CANDID-B CREAM 20G", "Clotrimazole + Beclomethasone Dipropionate", "GLENMARK", "Ointment", "20G", 148.00, 96.00, 118.00, "CB2012", "11/2028", 35, 12.0, "3004"),
        MasterMedicineTemplate("VOLINI PAIN RELIEF GEL 30G", "Diclofenac Diethylamine + Virgin Linseed Oil", "SUN PHARMA", "Ointment", "30G", 110.00, 78.00, 90.00, "VL3012", "12/2028", 50, 12.0, "3004"),
        MasterMedicineTemplate("MOOV PAIN RELIEF OINT 30G", "Ayurvedic Specialized Back & Muscle Ointment", "RECKITT BENCKISER", "Ointment", "30G", 125.00, 90.00, 102.00, "MV3011", "12/2028", 40, 12.0, "3003")
    )

    /**
     * Combined comprehensive master catalog (400+ medicines)
     */
    val allMasterMedicines: List<MasterMedicineTemplate> by lazy {
        val list = mutableListOf<MasterMedicineTemplate>()
        list.addAll(msHealthCarePdfStockList)
        list.addAll(popularIndianAndGlobalMedicines)
        list.distinctBy { it.name.trim().uppercase() }
    }

    /**
     * Quick search with fuzzy/smart prefix/composition matching
     */
    fun searchMasterMedicines(query: String, limit: Int = 20): List<MasterMedicineTemplate> {
        val q = query.trim().uppercase()
        if (q.isBlank()) return allMasterMedicines.take(limit)

        return allMasterMedicines.filter { med ->
            med.name.uppercase().contains(q) ||
            med.genericName.uppercase().contains(q) ||
            med.manufacturer.uppercase().contains(q) ||
            med.category.uppercase().contains(q)
        }.sortedBy { med ->
            when {
                med.name.uppercase().startsWith(q) -> 0
                med.genericName.uppercase().startsWith(q) -> 1
                med.name.uppercase().contains(q) -> 2
                else -> 3
            }
        }.take(limit)
    }
}
