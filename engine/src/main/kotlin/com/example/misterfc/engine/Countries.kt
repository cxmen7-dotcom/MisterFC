package com.example.misterfc.engine

/**
 * Países jugables. Todos los clubes y jugadores son inventados: se usan nombres comunes
 * y ciudades medianas, sin clubes ni futbolistas reales.
 */
class Country(
    val id: Int,
    val name: String,
    val flag: String,
    val league: String,
    val divisions: List<String>,
    val tagline: String,
    /** true: "Place United" (estilo inglés). false: "Prefijo Place". */
    val suffixStyle: Boolean,
    val prefixes: List<String>,
    val places: List<String>,
    val first: List<String>,
    val last: List<String>
)

private fun l(s: String): List<String> = s.split(",").map { it.trim() }.filter { it.isNotEmpty() }

object Countries {
    val all: List<Country> = listOf(
        Country(
            1, "Colombia", "🇨🇴", "Liga Colombiana", listOf("Primera A", "Primera B", "Segunda", "Tercera"),
            "Talento, garra y mucha pasión", false,
            l("Halcones,Cóndores,Jaguares,Lobos,Tiburones,Panteras,Atlético,Unión,Deportivo,Juventud,Sporting,Academia"),
            l("Palmira,Tuluá,Buga,Cartago,Sincelejo,Montería,Valledupar,Riohacha,Ibagué,Neiva,Pasto,Popayán,Manizales,Armenia,Cúcuta,Tunja,Villavicencio,Yopal,Florencia,Quibdó,Apartadó,Envigado,Itagüí,Sabaneta,Rionegro,Girardot,Fusagasugá,Zipaquirá,Chía,Barrancabermeja,Ocaña,Aguachica,Lorica,Magangué,Turbo,Tumaco,Duitama,Sogamoso,Pitalito,Espinal,Honda,La Dorada,Chinchiná,Dosquebradas,Calarcá,Caicedonia"),
            l("Juan,Santiago,Sebastián,Camilo,Andrés,Mateo,Daniel,Felipe,Julián,Esteban,Brayan,Yeison,Wilmer,Carlos,Jhon,Duván,Luis,Kevin,Alejandro,Nicolás,Johan,Stiven,Dayro,Éder,Davinson,Cristian,Miguel,Jefferson,Edwin,Mauricio,Leonardo,Fredy,Víctor,Óscar,Hernán,Diego,Jorge,Iván,Ramiro,Faustino"),
            l("Rodríguez,Gómez,Martínez,Hernández,López,Ramírez,Castaño,Ospina,Valencia,Cuesta,Mosquera,Restrepo,Zapata,Arango,Villa,Londoño,Cárdenas,Murillo,Quintero,Bedoya,Montoya,Giraldo,Mejía,Sánchez,Pérez,Rojas,Vargas,Ortiz,Salazar,Parra,Cano,Duque,Henao,Orozco,Marín,Patiño,Tamayo,Cifuentes,Lozano,Becerra")
        ),
        Country(
            2, "México", "🇲🇽", "Liga Mexicana", listOf("Primera", "Ascenso", "Segunda", "Tercera"),
            "Fútbol de estadio lleno", false,
            l("Halcones,Tiburones,Jaguares,Lobos,Mineros,Alacranes,Venados,Cañoneros,Atlético,Deportivo,Unión,Dorados"),
            l("Celaya,Irapuato,Zacatecas,Durango,Tepic,Colima,Morelia,Uruapan,Zamora,Querétaro,Tlaxcala,Cuernavaca,Oaxaca,Tapachula,Tuxtla,Campeche,Chetumal,Cancún,Mérida,Villahermosa,Coatzacoalcos,Minatitlán,Poza Rica,Tampico,Reynosa,Matamoros,Saltillo,Torreón,Chihuahua,Hermosillo,La Paz,Ensenada,Mexicali,Aguascalientes,Guanajuato,Salamanca,Tehuacán,Orizaba,Córdoba,Xalapa,Pátzcuaro,Zitácuaro,Navojoa,Guaymas,Los Mochis,Ciudad Victoria"),
            l("José,Juan,Luis,Carlos,Miguel,Jesús,Ángel,Fernando,Ricardo,Alejandro,Eduardo,Héctor,Raúl,Adrián,Emilio,Ramón,Hugo,Omar,Ulises,Isaac,Gael,Diego,Iván,Rubén,Gerardo,Armando,Efraín,Axel,Edson,Leonardo,Rodolfo,Sergio,Pablo,Víctor,Mauricio,César,Bryan,Jair,Uriel,Joaquín"),
            l("Hernández,García,Martínez,López,González,Pérez,Rodríguez,Sánchez,Ramírez,Cruz,Flores,Gómez,Morales,Vázquez,Jiménez,Reyes,Díaz,Torres,Gutiérrez,Ruiz,Mendoza,Aguilar,Ortiz,Castillo,Moreno,Romero,Álvarez,Domínguez,Guerrero,Ramos,Salazar,Medina,Rojas,Silva,Ibarra,Zamora,Cervantes,Montes,Ochoa,Santana")
        ),
        Country(
            3, "Argentina", "🇦🇷", "Liga Argentina", listOf("Primera", "Nacional", "Federal A", "Federal B"),
            "Garra, técnica y potrero", false,
            l("Atlético,Deportivo,Unión,Defensores,Sportivo,Juventud,Argentino,Social,Halcones,Pumas,Cóndores"),
            l("Junín,Pergamino,Tandil,Olavarría,Azul,Río Cuarto,Villa María,San Rafael,Concordia,Paraná,Gualeguaychú,Resistencia,Posadas,Formosa,Neuquén,Cipolletti,Trelew,Comodoro,Río Gallegos,Ushuaia,Salta,Jujuy,Tucumán,Catamarca,La Rioja,San Juan,Villa Mercedes,Zárate,Campana,Luján,Chivilcoy,Necochea,Venado Tuerto,Reconquista,Sunchales,Rafaela,Chascomús,Dolores,Trenque Lauquen,General Pico,Santa Rosa,Bariloche,Esquel,Puerto Madryn,Oberá,Goya"),
            l("Matías,Nicolás,Franco,Lucas,Facundo,Agustín,Santiago,Tomás,Maximiliano,Federico,Gonzalo,Ezequiel,Leandro,Emiliano,Lautaro,Joaquín,Ramiro,Bruno,Julián,Ignacio,Cristian,Rodrigo,Gastón,Brian,Axel,Damián,Marcos,Hernán,Claudio,Mauro,Nahuel,Thiago,Valentín,Braian,Alan,Leonel,Pablo,Sergio,Diego,Fabricio"),
            l("González,Rodríguez,Gómez,Fernández,López,Díaz,Martínez,Pérez,Romero,Sánchez,Álvarez,Torres,Ruiz,Ramírez,Flores,Benítez,Acosta,Medina,Herrera,Suárez,Aguirre,Giménez,Gutiérrez,Pereyra,Rojas,Molina,Castro,Ortiz,Silva,Núñez,Luna,Juárez,Cabrera,Ríos,Morales,Domínguez,Peralta,Vega,Godoy,Ledesma")
        ),
        Country(
            4, "Brasil", "🇧🇷", "Liga Brasileña", listOf("Serie A", "Serie B", "Serie C", "Serie D"),
            "Ritmo, regate y jogo bonito", false,
            l("União,Atlético,Esporte,Sport,Juventude,Estrela,Tigres,Leões,Águias,Falcões,Real,Operário"),
            l("Londrina,Maringá,Cascavel,Joinville,Blumenau,Chapecó,Caxias,Pelotas,Santa Maria,Uberlândia,Uberaba,Juiz de Fora,Montes Claros,Ipatinga,Petrópolis,Volta Redonda,Macaé,Vitória da Conquista,Feira de Santana,Ilhéus,Caruaru,Petrolina,Mossoró,Campina Grande,Imperatriz,Marabá,Santarém,Rio Branco,Palmas,Anápolis,Rondonópolis,Dourados,Bauru,Marília,Sorocaba,Ribeirão Preto,Franca,Americana,Piracicaba,Taubaté,Jundiaí,Limeira,Passo Fundo,Itajaí,Criciúma,Foz do Iguaçu"),
            l("João,Pedro,Lucas,Gabriel,Mateus,Rafael,Thiago,Bruno,Felipe,Gustavo,Leandro,Rodrigo,Vinícius,Caio,Diego,Eduardo,Fábio,Henrique,Igor,Leonardo,Marcelo,Nathan,Otávio,Paulo,Ricardo,Samuel,Tiago,Victor,Wesley,Yuri,Alan,Davi,Danilo,Jonas,Kauã,Luan,Murilo,Renan,Washington,Adriano"),
            l("Silva,Santos,Oliveira,Souza,Pereira,Costa,Rodrigues,Almeida,Nascimento,Lima,Araújo,Fernandes,Carvalho,Gomes,Martins,Rocha,Ribeiro,Alves,Monteiro,Mendes,Barros,Freitas,Barbosa,Pinto,Moura,Cavalcanti,Dias,Teixeira,Correia,Cardoso,Nunes,Vieira,Machado,Campos,Azevedo,Moreira,Cunha,Ramos,Lopes,Batista")
        ),
        Country(
            5, "España", "🇪🇸", "Liga Española", listOf("Primera", "Segunda", "Tercera", "Cuarta"),
            "Posesión, táctica y cantera", false,
            l("Real,Atlético,Unión Deportiva,Club Deportivo,Sporting,Racing,Juventud,Estrella,Cultural,Lobos,Halcones"),
            l("Alcoy,Gandía,Torrevieja,Lorca,Cieza,Linares,Jaén,Úbeda,Motril,Antequera,Ronda,Algeciras,Jerez,Écija,Utrera,Mérida,Plasencia,Talavera,Toledo,Cuenca,Guadalajara,Segovia,Ávila,Zamora,Benavente,Ponferrada,Astorga,Ferrol,Lugo,Ourense,Pontevedra,Avilés,Laredo,Irún,Tudela,Calahorra,Monzón,Calatayud,Teruel,Reus,Tortosa,Lleida,Manresa,Vic,Figueres,Sagunto"),
            l("Alejandro,Pablo,Daniel,Adrián,Javier,Sergio,David,Álvaro,Raúl,Iván,Rubén,Jorge,Marcos,Mario,Diego,Hugo,Carlos,Manuel,Enrique,Ignacio,Víctor,Borja,Aitor,Iker,Unai,Xabier,Jordi,Marc,Oriol,Pau,Gonzalo,Rafael,Santi,Fran,Nacho,Ander,Joel,Lluís,Guillermo,Íñigo"),
            l("García,Fernández,González,Rodríguez,López,Martínez,Sánchez,Pérez,Gómez,Martín,Jiménez,Ruiz,Hernández,Díaz,Moreno,Muñoz,Álvarez,Romero,Alonso,Gutiérrez,Navarro,Torres,Domínguez,Vázquez,Ramos,Gil,Serrano,Blanco,Molina,Morales,Suárez,Ortega,Delgado,Castro,Ortiz,Rubio,Marín,Sanz,Iglesias,Núñez")
        ),
        Country(
            6, "Inglaterra", "\uD83C\uDFF4\uDB40\uDC67\uDB40\uDC62\uDB40\uDC65\uDB40\uDC6E\uDB40\uDC67\uDB40\uDC7F", "Liga Inglesa", listOf("División 1", "División 2", "División 3", "División 4"),
            "Intensidad, balón largo y estadios", true,
            l("Town,United,Rovers,Athletic,Albion,Wanderers,Rangers,City,County,Borough,Vale,Orient"),
            l("Ashbourne,Bideford,Cheshunt,Dunstable,Eastleigh,Fareham,Gosport,Kendal,Lymington,Marlow,Newbury,Oakham,Penrith,Ramsgate,Stroud,Uckfield,Wetherby,Alnwick,Bakewell,Buxton,Corby,Crewe,Dorking,Evesham,Frome,Grantham,Hexham,Ilkley,Keswick,Louth,Malvern,Nantwich,Ormskirk,Pickering,Ripon,Skipton,Thirsk,Tiverton,Wantage,Whitby,Wincanton,Witney,Yarm,Banbury,Bicester,Cirencester"),
            l("Jack,Harry,Oliver,George,Charlie,Jacob,Thomas,Oscar,William,James,Joshua,Liam,Callum,Connor,Ryan,Luke,Ben,Sam,Daniel,Reece,Jordan,Kyle,Declan,Ethan,Mason,Nathan,Tyler,Adam,Alfie,Archie,Freddie,Harvey,Leon,Marcus,Ollie,Rhys,Scott,Toby,Zach,Dominic"),
            l("Smith,Jones,Taylor,Brown,Williams,Wilson,Evans,Thomas,Roberts,Johnson,Walker,Wright,Robinson,Thompson,White,Hughes,Edwards,Green,Hall,Wood,Harris,Lewis,Martin,Jackson,Clarke,Turner,Hill,Scott,Cooper,Morris,Ward,Moore,King,Watson,Baker,Harrison,Morgan,Patel,Murphy,Bennett")
        )
    )

    fun get(id: Int): Country? = all.firstOrNull { it.id == id }
    fun flag(id: Int): String = get(id)?.flag ?: ""

    fun clubName(c: Country, place: String, prefix: String): String =
        if (c.suffixStyle) "$place $prefix" else "$prefix $place"
}
