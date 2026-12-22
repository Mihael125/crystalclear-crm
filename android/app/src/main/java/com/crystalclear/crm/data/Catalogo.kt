package com.crystalclear.crm.data

/** Catálogo con el que empieza la empresa: se sube a la nube la primera vez que entra el Dueño. */
object Catalogo {
    val proveedores = listOf(
        Proveedor(
            "ww", "Waterworld USA", telefono = "281-933-5777", contacto = "Claudia Imamovic",
            notas = "13550 S Gessner Rd, Missouri City, TX 77489 · waterworldusa.com · Cuenta CRYSCLT-TX24 · " +
                "Pago inmediato · Devoluciones en 14 días con número de ticket · Daños o faltantes: reportar en 48 h",
        ),
        Proveedor(
            "sw", "Safeway Water", contacto = "Josiah",
            notas = "18638 Kermier Rd, Hockley, TX 77447 · Pago COD · Se recoge en tienda (Will Call)",
        ),
    )

    // Sacado de las facturas de Waterworld y Safeway (dic. 2026).
    // Costo = precio por unidad que se paga, ya con descuento. En "modelo" va la descripción
    // original en inglés para que la compra rápida también entienda esos nombres.
    val sistemas = listOf(
        // Waterworld USA
        Sistema("w_soft15", "Suavizador HydroSpring 1.5 cu ft", "ww", "Softener WS1CSM 1.5 cuft resin", codigo = "SYS-HYDROSPRING-L", costo = "$595.54"),
        Sistema("w_soft10cat", "Suavizador HydroSpring 1.0 cu ft con carbón catalítico", "ww", "Softener WS1CSM 1.0 cuft resin 0.5 catalytic carbon", codigo = "SYS-HYDROSPRING-L-CAT", costo = "$641.87"),
        Sistema("w_poe", "Filtro casa completa Clack 10x54 con carbón catalítico", "ww", "POE Clack 1.25 in/out 10x54 42 lbs cat carbon whole house", codigo = "SYS-POE-1054-IOTH125-CAT", costo = "$394.15"),
        Sistema("w_ro600", "Ósmosis inversa IntelliClear RO600 sin tanque", "ww", "IntelliClear RO600 system 600 GPD tankless osmosis", codigo = "SYS-INTELLICLEAR-RO600-01", costo = "$209.00"),
        Sistema("w_alk", "Filtro alcalino IntelliClear RO600", "ww", "IntelliClear RO600 alkaline filter", codigo = "IC-PCB-ALK", costo = "$22.33", categoria = "Filtros de repuesto"),
        Sistema("w_bypass", "Válvula bypass Clack WS1", "ww", "Clack WS1 bypass valve", codigo = "CLK-V3006", costo = "$28.99", categoria = "Conexiones y accesorios"),
        Sistema("w_codo1", "Codo Clack WS1 1\" NPT macho", "ww", "Clack WS1 fitting 1 plastic male threaded elbow", codigo = "CLK-V3007", costo = "$6.98", categoria = "Conexiones y accesorios"),
        Sistema("w_codo34", "Codos Clack WS1 3/4\"x1\" PVC (par)", "ww", "Clack WS1 fitting 3/4x1 PVC solvent elbow set of two", codigo = "CLK-V300701", costo = "$6.77", categoria = "Conexiones y accesorios"),
        Sistema("w_cubierta", "Cubierta para clima Clack WS1 blanca", "ww", "Clack WS1 weather cover white", codigo = "CLK-V3175WCW", costo = "$10.93", categoria = "Conexiones y accesorios"),
        Sistema("w_chaqueta", "Chaqueta negra para tanque 10x54", "ww", "Plastic welded round jacket black 10x54", codigo = "JKT-1054-BK", costo = "$24.65", categoria = "Conexiones y accesorios"),
        Sistema("w_sal", "Sal en pellets Tru-Soft 40 lb", "ww", "Yellow bag Tru-Soft evaporated sodium pellets salt", codigo = "SALT-NACL-40P", costo = "$8.15", categoria = "Sal"),
        // Safeway Water
        Sistema("s_soft15", "Suavizador 1.5 cu ft (tanque de sal 15x17)", "sw", "Water softener 1.5 cuft 10% resin brine tank", codigo = "CCW-150-10%", costo = "$521.29"),
        Sistema("s_soft25", "Suavizador 2.5 cu ft (tanque de sal 18x40)", "sw", "Water softener 2.5 cuft 10% resin brine tank", codigo = "CCW-250-10%", costo = "$694.37"),
        Sistema("s_casa15", "Filtro casa completa 1.5 cu ft con carbón catalítico", "sw", "Whole house filter in/out head 1.5 cuft cat carbon", codigo = "CCW-150-NE-CAT", costo = "$350.00"),
        Sistema("s_casa25", "Filtro casa completa 2.5 cu ft Katalox Light", "sw", "Whole house filter backwashing valve 2.5 cuft Katalox Light", codigo = "CCW-250-IZL", costo = "$628.06"),
        Sistema("s_mixbed", "Unidad Mixbed (resina + carbón catalítico)", "sw", "Mixbed unit 1 cuft 10% resin 1/2 cuft cat carbon", codigo = "CCW-MIXBED-150", costo = "$550.00"),
        Sistema("s_ro50", "Ósmosis inversa Hydronix 4 etapas 50 GPD", "sw", "Hydronix 4 stage RO 3/8 complete 50 GPD osmosis", codigo = "HYD-RO-450Q38", costo = "$120.00"),
        Sistema("s_uv21", "Sistema UV 21 GPM", "sw", "UV system disinfection 21 GPM 1 MNPT ultravioleta", codigo = "SWUV-21E", costo = "$586.57"),
        Sistema("s_bigblue", "Carcasa Big Blue 20\" gris con kit", "sw", "20 Big Blue grey housing mounting kit wrench", codigo = "HYD-BBGR20-NF", costo = "$66.10", categoria = "Filtros de repuesto"),
        Sistema("s_sed", "Filtro de sedimento 4.5x20, 20 micras", "sw", "Hydronix NSF sediment filter 4.5 x 20 20M", codigo = "HYD-SDC-45-2020", costo = "$15.55", categoria = "Filtros de repuesto"),
        Sistema("s_codo1", "Kit codo 1\" NPT macho", "sw", "Fitting kit 1 NPT male threaded elbow", codigo = "KV3007", costo = "$5.27", categoria = "Conexiones y accesorios"),
        Sistema("s_codo34", "Kit codo 3/4-1\" socket", "sw", "Fitting kit 3/4-1 solv female socket elbow", codigo = "KV3007-01", costo = "$5.27", categoria = "Conexiones y accesorios"),
        Sistema("s_sal", "Sal en pellets Southwest Salt 40 lb", "sw", "Salt pellets 40lb bags Southwest Salt", codigo = "SWSALT40", costo = "$6.50", categoria = "Sal"),
    )
}
