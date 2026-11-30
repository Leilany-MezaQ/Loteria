package com.loteria.app

object Cards {
    const val TOTAL = 54
    const val ASPECT = 0.69f // ancho / alto de cada carta

    val names = listOf(
        "La Rosa",
        "La Botella",
        "El Diablo",
        "La Chalupa",
        "El Violonchelo",
        "La Bandera",
        "La Pera",
        "El Barril",
        "La Escalera",
        "El Cántaro",
        "La Estrella",
        "La Sirena",
        "El Apache",
        "La Sandía",
        "La Dama",
        "La Maceta",
        "El Gallo",
        "El Catrín",
        "El Paraguas",
        "El Árbol",
        "El Melón",
        "El Valiente",
        "El Gorrito",
        "La Muerte",
        "El Bandolón",
        "La Garza",
        "El Pájaro",
        "La Mano",
        "La Bota",
        "La Luna",
        "El Cotorro",
        "El Borracho",
        "El Negrito",
        "El Corazón",
        "El Tambor",
        "El Camarón",
        "Las Jaras",
        "El Músico",
        "La Araña",
        "El Soldado",
        "El Cazo",
        "El Mundo",
        "El Nopal",
        "El Alacrán",
        "La Calavera",
        "La Campana",
        "El Venado",
        "El Sol",
        "La Corona",
        "El Pino",
        "El Pescado",
        "La Palma",
        "El Arpa",
        "La Rana"
    )

    val drawables = listOf(
        R.drawable.card_01,
        R.drawable.card_02,
        R.drawable.card_03,
        R.drawable.card_04,
        R.drawable.card_05,
        R.drawable.card_06,
        R.drawable.card_07,
        R.drawable.card_08,
        R.drawable.card_09,
        R.drawable.card_10,
        R.drawable.card_11,
        R.drawable.card_12,
        R.drawable.card_13,
        R.drawable.card_14,
        R.drawable.card_15,
        R.drawable.card_16,
        R.drawable.card_17,
        R.drawable.card_18,
        R.drawable.card_19,
        R.drawable.card_20,
        R.drawable.card_21,
        R.drawable.card_22,
        R.drawable.card_23,
        R.drawable.card_24,
        R.drawable.card_25,
        R.drawable.card_26,
        R.drawable.card_27,
        R.drawable.card_28,
        R.drawable.card_29,
        R.drawable.card_30,
        R.drawable.card_31,
        R.drawable.card_32,
        R.drawable.card_33,
        R.drawable.card_34,
        R.drawable.card_35,
        R.drawable.card_36,
        R.drawable.card_37,
        R.drawable.card_38,
        R.drawable.card_39,
        R.drawable.card_40,
        R.drawable.card_41,
        R.drawable.card_42,
        R.drawable.card_43,
        R.drawable.card_44,
        R.drawable.card_45,
        R.drawable.card_46,
        R.drawable.card_47,
        R.drawable.card_48,
        R.drawable.card_49,
        R.drawable.card_50,
        R.drawable.card_51,
        R.drawable.card_52,
        R.drawable.card_53,
        R.drawable.card_54
    )

    /** 12 avatares (recortes circulares de cartas): Gallo, Rosa, Sol, Luna, Sirena, Catrin,
     *  Venado, Rana, Diablo, Calavera, Musico, Corona. Mismo orden que server/public/avatars. */
    val avatars = listOf(
        R.drawable.avatar_00, R.drawable.avatar_01, R.drawable.avatar_02, R.drawable.avatar_03,
        R.drawable.avatar_04, R.drawable.avatar_05, R.drawable.avatar_06, R.drawable.avatar_07,
        R.drawable.avatar_08, R.drawable.avatar_09, R.drawable.avatar_10, R.drawable.avatar_11,
    )
    val avatarNames = listOf(
        "Gallo", "Rosa", "Sol", "Luna", "Sirena", "Catrin",
        "Venado", "Rana", "Diablo", "Calavera", "Musico", "Corona",
    )

    fun name(id: Int): String = names.getOrElse(id - 1) { "" }
    fun avatar(i: Int): Int = avatars[i.coerceIn(0, avatars.size - 1)]
    fun res(id: Int): Int = drawables[(id - 1).coerceIn(0, TOTAL - 1)]
}

/** Figuras ganadoras sobre la tabla 4x4 (indices 0..15). Igual que en el servidor. */
object Patterns {
    private val all: List<Pair<String, List<Int>>> = buildList {
        for (r in 0..3) add("Fila ${r + 1}" to (0..3).map { r * 4 + it })
        for (c in 0..3) add("Columna ${c + 1}" to (0..3).map { it * 4 + c })
        add("Diagonal" to listOf(0, 5, 10, 15))
        add("Diagonal" to listOf(3, 6, 9, 12))
        add("Cuatro esquinas" to listOf(0, 3, 12, 15))
        add("Centro" to listOf(5, 6, 9, 10))
        add("Tabla llena" to (0..15).toList())
    }

    /** Indices de la primera figura completa (para iluminarla en la tabla). */
    fun cells(markedIdx: Set<Int>): List<Int> =
        all.firstOrNull { (_, cells) -> cells.all { it in markedIdx } }?.second ?: emptyList()

    fun find(markedIdx: Set<Int>): String? =
        all.firstOrNull { (_, cells) -> cells.all { it in markedIdx } }?.first
}
