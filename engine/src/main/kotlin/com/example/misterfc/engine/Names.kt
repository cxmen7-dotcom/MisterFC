package com.example.misterfc.engine

/** Nombres inventados: no se usan clubes ni jugadores reales. */
object Names {
    val first = listOf(
        "Mateo", "Santiago", "Sebastián", "Nicolás", "Andrés", "Julián", "Camilo", "Diego", "Alejandro", "Daniel",
        "Felipe", "Javier", "Lucas", "Martín", "Pablo", "Sergio", "Iván", "Rafael", "Tomás", "Hugo", "Álvaro",
        "Bruno", "Emilio", "Gonzalo", "Ricardo", "Óscar", "Adrián", "Cristian", "Esteban", "Fabián", "Joaquín",
        "Leandro", "Marcos", "Néstor", "Rodrigo", "Samuel", "Víctor", "Xavier", "Yago", "Mauricio", "Jorge",
        "Luis", "Carlos", "Miguel", "Raúl", "Ángel", "Enzo", "Thiago", "Gael", "Ismael"
    )
    val last = listOf(
        "García", "Rodríguez", "Martínez", "López", "González", "Pérez", "Sánchez", "Ramírez", "Torres", "Flores",
        "Rivera", "Gómez", "Díaz", "Cruz", "Morales", "Reyes", "Ortiz", "Gutiérrez", "Chávez", "Ramos", "Vargas",
        "Castillo", "Jiménez", "Moreno", "Romero", "Herrera", "Medina", "Aguilar", "Vega", "Castro", "Rojas",
        "Mendoza", "Silva", "Navarro", "Ibáñez", "Cortés", "Paredes", "Salazar", "Cabrera", "Pacheco", "Fuentes",
        "Ríos", "Campos", "Soto", "Lara", "Bravo", "Peña", "Arias", "Núñez", "Delgado"
    )
    val prefixes = listOf(
        "Deportivo", "Atlético", "Unión", "Sporting", "Real", "Racing", "Club", "Juventud", "Olimpia", "Academia"
    )
    val places = listOf(
        "Valdoria", "Montecruz", "Riobravo", "Costaluz", "Sierra Alta", "Puertoclaro", "Lomaverde", "Fuenteroca",
        "Altamira del Sur", "Santa Elvira", "Villanova", "Piedraluna", "Campoalegre", "Roblealto", "Bahía Serena",
        "Cerrobello", "Marisol", "Tierraviva", "Aguaclara", "Peñarroja", "Vallesol", "Torrealba", "San Teodoro",
        "Brisamar", "Cumbres", "Ríoseco", "Llanogrande", "Altozano", "Nueva Esperanza", "Colinas del Norte",
        "Mirador", "Puenteviejo", "Arroyoverde", "Cañaveral", "Lagoazul", "Serranía", "Quebradahonda", "Floresta",
        "Solaris", "Monteclaro", "Playaluna", "Vistahermosa"
    )
    /** Marcas inventadas: tier 1 locales, 2 nacionales (prestigio 40+), 3 globales (prestigio 65+). cat: 0 banca, 1 motor, 2 tecnología, 3 bebidas, 4 aerolíneas, 5 deporte, 6 energía, 7 alimentación, 8 industria. */
    class Brand(val name: String, val cat: Int, val tier: Int)
    val CAT_NAMES = listOf("Banca y seguros", "Automoción", "Tecnología y telecom", "Bebidas", "Aerolíneas", "Ropa deportiva", "Energía", "Alimentación", "Industria")
    val brands = listOf(
        Brand("Aceros Norte", 8, 1), Brand("Banco Vallés", 0, 1), Brand("Cervezas Lobo", 3, 1), Brand("Telecom Andina", 2, 1),
        Brand("Seguros Fénix", 0, 1), Brand("Café Alba", 7, 1), Brand("Motores Zeta", 1, 1), Brand("Lácteos Prado", 7, 1),
        Brand("Inmobiliaria Sol", 8, 1), Brand("Cementos Roca", 8, 1), Brand("Energía Cóndor", 6, 1), Brand("Supermercados Ola", 7, 1),
        Brand("Aeroandes", 4, 2), Brand("Banco Meridiano", 0, 2), Brand("Nexora Móviles", 2, 2), Brand("Volta Motors", 1, 2),
        Brand("Kinetic Sport", 5, 2), Brand("Aqua Vita", 3, 2), Brand("Petrolera Atlas", 6, 2), Brand("Aurelia Seguros", 0, 2), Brand("Casa Mirador", 7, 2),
        Brand("Aurelian Motors", 1, 3), Brand("Vektra Autos", 1, 3), Brand("Cielo Global Airways", 4, 3), Brand("Quantora Tech", 2, 3),
        Brand("Strivo Sport", 5, 3), Brand("Titán Rush", 3, 3), Brand("Capital Boreal", 0, 3), Brand("Helion Energía", 6, 3), Brand("Orbitel", 2, 3), Brand("Banco Vértice", 0, 3)
    )
    val sponsors = listOf(
        "Aceros Norte", "Banco Vallés", "Cervezas Lobo", "Telecom Andina", "Seguros Fénix", "Café Alba",
        "Motores Zeta", "Lácteos Prado", "Inmobiliaria Sol", "Cementos Roca", "Energía Cóndor", "Supermercados Ola"
    )
}
