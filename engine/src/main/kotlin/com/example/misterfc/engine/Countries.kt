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
    private val base: List<Country> = listOf(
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
            6, "Inglaterra", "🇬🇧", "Liga Inglesa", listOf("División 1", "División 2", "División 3", "División 4"),
            "Intensidad, balón largo y estadios", true,
            l("Town,United,Rovers,Athletic,Albion,Wanderers,Rangers,City,County,Borough,Vale,Orient"),
            l("Ashbourne,Bideford,Cheshunt,Dunstable,Eastleigh,Fareham,Gosport,Kendal,Lymington,Marlow,Newbury,Oakham,Penrith,Ramsgate,Stroud,Uckfield,Wetherby,Alnwick,Bakewell,Buxton,Corby,Crewe,Dorking,Evesham,Frome,Grantham,Hexham,Ilkley,Keswick,Louth,Malvern,Nantwich,Ormskirk,Pickering,Ripon,Skipton,Thirsk,Tiverton,Wantage,Whitby,Wincanton,Witney,Yarm,Banbury,Bicester,Cirencester"),
            l("Jack,Harry,Oliver,George,Charlie,Jacob,Thomas,Oscar,William,James,Joshua,Liam,Callum,Connor,Ryan,Luke,Ben,Sam,Daniel,Reece,Jordan,Kyle,Declan,Ethan,Mason,Nathan,Tyler,Adam,Alfie,Archie,Freddie,Harvey,Leon,Marcus,Ollie,Rhys,Scott,Toby,Zach,Dominic"),
            l("Smith,Jones,Taylor,Brown,Williams,Wilson,Evans,Thomas,Roberts,Johnson,Walker,Wright,Robinson,Thompson,White,Hughes,Edwards,Green,Hall,Wood,Harris,Lewis,Martin,Jackson,Clarke,Turner,Hill,Scott,Cooper,Morris,Ward,Moore,King,Watson,Baker,Harrison,Morgan,Patel,Murphy,Bennett")
        ),
        Country(
            7, "Uruguay", "🇺🇾", "Liga Uruguaya", listOf("Primera", "Segunda", "Tercera", "Cuarta"),
            "Garra charrúa y fútbol de barrio", false,
            l("Atlético,Unión,Deportivo,Juventud,Sporting,Academia,Zorros,Teros,Carpinchos,Ñandúes,Horneros,Gauchos"),
            l("Salto,Paysandú,Rivera,Tacuarembó,Melo,Mercedes,Artigas,Minas,Maldonado,Durazno,Florida,Colonia,Rocha,Treinta y Tres,Fray Bentos,Trinidad,San José,Canelones,Las Piedras,Pando,Dolores,Young,Carmelo,Rosario,Nueva Helvecia,Tala,Santa Lucía,Aiguá,Bella Unión,Chuy,Castillos,Lascano,San Carlos,Piriápolis,Atlántida,Salinas,Progreso,Sauce,Cardona,Juan Lacaze"),
            l("Santiago,Matías,Nicolás,Facundo,Agustín,Maximiliano,Emiliano,Federico,Gonzalo,Sebastián,Martín,Rodrigo,Diego,Bruno,Joaquín,Franco,Lucas,Ignacio,Mauricio,Leandro,Gastón,Ezequiel,Ramiro,Bautista,Thiago,Valentín,Marcelo,Alejandro,Gerardo,Álvaro,Cristian,Damián,Fabricio,Guillermo,Hernán,Jonathan,Kevin,Nahuel,Octavio,Pablo"),
            l("Rodríguez,Fernández,González,Pérez,Silva,Núñez,Techera,Acosta,Benítez,Cabrera,Correa,Díaz,Duarte,Ferreira,Gutiérrez,Machado,Maidana,Olivera,Pintos,Rivero,Sosa,Suárez,Viera,Zabala,Barrios,Cardozo,De León,Delgado,Echeverría,Garay,López,Márquez,Medina,Méndez,Morales,Ortiz,Pereira,Ramos,Rocha,Romero")
        ),
        Country(
            8, "Chile", "🇨🇱", "Liga Chilena", listOf("Primera", "Segunda", "Tercera", "Cuarta"),
            "Pasión del sur y garra andina", false,
            l("Unión,Deportivo,Atlético,Juventud,Sporting,Academia,Cóndores,Pumas,Zorros,Guanacos,Copihues,Araucanos"),
            l("Rancagua,Talca,Curicó,Chillán,Concepción,Temuco,Valdivia,Osorno,Puerto Montt,Punta Arenas,Coquimbo,La Serena,Ovalle,Illapel,Los Andes,San Felipe,Quillota,Quilpué,Melipilla,Talagante,Linares,Cauquenes,Angol,Lautaro,Villarrica,Pucón,Castro,Ancud,Coyhaique,Calama,Antofagasta,Iquique,Arica,Copiapó,Vallenar,San Antonio,Peñaflor,Buin,Los Ángeles,Lota"),
            l("Matías,Benjamín,Vicente,Martín,Joaquín,Tomás,Agustín,Maximiliano,Cristóbal,Sebastián,Felipe,Nicolás,Diego,Ignacio,Javier,Gonzalo,Esteban,Claudio,Marcelo,Rodrigo,Patricio,Eduardo,Mauricio,Bastián,Fabián,Iván,Jorge,Luis,Pablo,Camilo,Renato,Sergio,Ricardo,Andrés,Franco,Gabriel,Héctor,Alexis,Arturo,Marco"),
            l("González,Muñoz,Rojas,Díaz,Pérez,Soto,Contreras,Silva,Martínez,Sepúlveda,Morales,Rodríguez,López,Fuentes,Hernández,Torres,Araya,Flores,Espinoza,Valenzuela,Castillo,Tapia,Reyes,Gutiérrez,Castro,Pizarro,Álvarez,Vásquez,Sánchez,Fernández,Ramírez,Carrasco,Gómez,Cortés,Herrera,Núñez,Jara,Vergara,Rivera,Figueroa")
        ),
        Country(
            9, "Perú", "🇵🇪", "Liga Peruana", listOf("Primera", "Segunda", "Tercera", "Cuarta"),
            "Altura, garra y hinchada fiel", false,
            l("Cóndores,Pumas,Alpacas,Vicuñas,Jaguares,Unión,Deportivo,Atlético,Juventud,Sporting,Academia,Inti"),
            l("Huancayo,Ayacucho,Cusco,Arequipa,Tacna,Moquegua,Puno,Juliaca,Cajamarca,Chachapoyas,Tarapoto,Moyobamba,Iquitos,Pucallpa,Huaraz,Chimbote,Trujillo,Chiclayo,Piura,Tumbes,Sullana,Huánuco,Tarma,Jauja,Abancay,Andahuaylas,Ica,Pisco,Chincha,Cañete,Huacho,Barranca,Huaral,Tingo María,Puerto Maldonado,Sicuani,Yurimaguas,Talara,Paita,Lambayeque"),
            l("Luis,Carlos,José,Juan,Miguel,Jorge,Víctor,César,Percy,Jefferson,Christian,Paolo,Renato,André,Edison,Raúl,Alberto,Wilmer,Anderson,Jhon,Kevin,Diego,Marco,Álex,Aldo,Pedro,Rodrigo,Fernando,Hugo,Óscar,Segundo,Eder,Brian,Joao,Gianluca,Piero,Sergio,Andy,Edgar,Yoshimar"),
            l("Quispe,Flores,Rodríguez,Sánchez,García,Huamán,Mamani,Chávez,Ramos,Torres,Vásquez,Díaz,Rojas,Castillo,Gonzales,Cruz,Vargas,Ríos,Cárdenas,Salazar,Guerrero,Paredes,Zegarra,Tapia,Palomino,Condori,Aguilar,Cáceres,Lara,Mendoza,Espinoza,Ortiz,Valverde,Carrillo,Farfán,Reyna,Hurtado,Gamarra,Ugarte,Salas")
        ),
        Country(
            10, "Ecuador", "🇪🇨", "Liga Ecuatoriana", listOf("Primera", "Segunda", "Tercera", "Cuarta"),
            "Fútbol de altura y velocidad", false,
            l("Cóndores,Pumas,Lobos,Tigres,Unión,Deportivo,Atlético,Juventud,Sporting,Academia,Delfines,Venados"),
            l("Ambato,Riobamba,Latacunga,Loja,Cuenca,Azogues,Machala,Portoviejo,Manta,Esmeraldas,Ibarra,Tulcán,Quevedo,Babahoyo,Milagro,Daule,Santo Domingo,Puyo,Tena,Macas,Zamora,Guaranda,Otavalo,Cayambe,Salinas,Playas,Jipijapa,Chone,Pasaje,Santa Rosa,Huaquillas,Cotacachi,Pelileo,Baños,Alausí,Catamayo,Macará,Vinces,Samborondón,Montecristi"),
            l("Luis,Carlos,José,Juan,Miguel,Jorge,Byron,Christian,Jefferson,Joao,Kevin,Brayan,Alan,Ángel,Erick,Enner,Moisés,Pervis,Piero,Gonzalo,Félix,Michael,Jhon,Bryan,Jordy,Segundo,Washington,Fidel,Édison,Wilmer,Cléver,Darío,Marlon,Pedro,Renato,Anderson,Diego,Alexander,Cristian,Ronald"),
            l("Cevallos,Caicedo,Mina,Estupiñán,Preciado,Plata,Páez,Hincapié,Palacios,Arboleda,Castillo,Ibarra,Torres,Quiñónez,Valencia,Vera,Cortez,Ayoví,Ordóñez,Mendoza,Rodríguez,González,Aguirre,Banguera,Chila,Mercado,Intriago,Franco,Ortiz,Sornoza,Cifuentes,Gruezo,Ramírez,Lastra,Pineida,Bolaños,Corozo,Angulo,Minda,Arreaga")
        ),
        Country(
            11, "Portugal", "🇵🇹", "Liga Portuguesa", listOf("Primeira", "Segunda", "Terceira", "Quarta"),
            "Técnica, talento y mucha cantera", false,
            l("Académico,União,Desportivo,Atlético,Juventude,Naval,Leões,Águias,Lobos,Falcões,Tubarões,Estrela"),
            l("Aveiro,Viseu,Guarda,Covilhã,Castelo Branco,Portalegre,Évora,Beja,Faro,Lagos,Tavira,Olhão,Setúbal,Barreiro,Almada,Sintra,Cascais,Mafra,Torres Vedras,Leiria,Tomar,Santarém,Coimbra,Figueira,Viana,Braga,Guimarães,Barcelos,Chaves,Bragança,Vila Real,Lamego,Peniche,Caldas,Abrantes,Elvas,Estremoz,Sines,Silves,Loulé"),
            l("João,Pedro,Rui,Tiago,Miguel,André,Bruno,Diogo,Rafael,Nuno,Ricardo,Gonçalo,Hugo,Filipe,Luís,Tomás,Francisco,Duarte,Carlos,Vasco,Daniel,Fábio,Sérgio,Marco,Paulo,Jorge,Henrique,Eduardo,Samuel,Gil,Rúben,Cláudio,Simão,Afonso,Mário,Nélson,Ivo,Vítor,Renato,Alexandre"),
            l("Silva,Santos,Ferreira,Pereira,Oliveira,Costa,Rodrigues,Martins,Jesus,Sousa,Fernandes,Gonçalves,Gomes,Lopes,Marques,Alves,Almeida,Ribeiro,Pinto,Carvalho,Teixeira,Moreira,Correia,Mendes,Nunes,Soares,Vieira,Monteiro,Cardoso,Rocha,Raposo,Neves,Coelho,Cruz,Cunha,Pires,Ramos,Reis,Simões,Antunes")
        ),
        Country(
            12, "Italia", "🇮🇹", "Liga Italiana", listOf("Prima", "Seconda", "Terza", "Quarta"),
            "Defensa de hierro y táctica", false,
            l("Audace,Virtus,Fortitudo,Unione,Atletico,Sporting,Libertas,Aurora,Alba,Stella,Leoni,Aquile"),
            l("Faenza,Imola,Cesena,Rimini,Forlì,Ravenna,Lecco,Como,Varese,Cremona,Mantova,Lodi,Pavia,Biella,Novara,Asti,Cuneo,Savona,Imperia,Lucca,Prato,Pistoia,Siena,Arezzo,Grosseto,Perugia,Terni,Foligno,Latina,Frosinone,Viterbo,Teramo,Chieti,Pescara,Campobasso,Benevento,Avellino,Salerno,Potenza,Matera"),
            l("Marco,Luca,Andrea,Matteo,Davide,Simone,Alessandro,Francesco,Lorenzo,Giovanni,Antonio,Stefano,Federico,Riccardo,Fabio,Daniele,Roberto,Paolo,Nicola,Giuseppe,Mattia,Gabriele,Emanuele,Enrico,Claudio,Massimo,Michele,Salvatore,Vincenzo,Pietro,Filippo,Samuele,Leonardo,Tommaso,Edoardo,Giacomo,Valerio,Cristian,Diego,Raffaele"),
            l("Rossi,Russo,Ferrari,Esposito,Bianchi,Romano,Colombo,Ricci,Marino,Greco,Bruno,Gallo,Conti,De Luca,Mancini,Costa,Giordano,Rizzo,Lombardi,Moretti,Barbieri,Fontana,Santoro,Mariani,Rinaldi,Caruso,Ferrara,Galli,Martini,Leone,Longo,Gentile,Martinelli,Vitale,Lombardo,Serra,Coppola,De Santis,Marchetti,Testa")
        ),
        Country(
            13, "Alemania", "🇩🇪", "Liga Alemana", listOf("Erste", "Zweite", "Dritte", "Vierte"),
            "Orden, físico y mentalidad ganadora", false,
            l("Sportfreunde,Concordia,Fortuna,Rot-Weiß,Blau-Weiß,Teutonia,Viktoria,Preußen,Falken,Adler,Löwen,Wölfe"),
            l("Detmold,Lippstadt,Siegen,Hamm,Münster,Osnabrück,Oldenburg,Emden,Lüneburg,Celle,Göttingen,Hildesheim,Goslar,Stendal,Dessau,Cottbus,Görlitz,Bautzen,Plauen,Zwickau,Gera,Jena,Weimar,Erfurt,Gotha,Suhl,Fulda,Hanau,Gießen,Marburg,Koblenz,Trier,Bingen,Worms,Speyer,Landau,Offenburg,Konstanz,Ulm,Aalen"),
            l("Lukas,Leon,Finn,Jonas,Felix,Paul,Maximilian,Tim,Jan,Niklas,Moritz,Tobias,Florian,Kevin,Marcel,Dominik,Sebastian,Stefan,Thomas,Michael,Andreas,Christian,Daniel,Markus,Patrick,Philipp,Fabian,Julian,Lars,Nils,Jannik,Timo,Max,Sven,Matthias,Kai,Robin,Benedikt,Dennis,Erik"),
            l("Müller,Schmidt,Schneider,Fischer,Weber,Meyer,Wagner,Becker,Schulz,Hoffmann,Schäfer,Koch,Bauer,Richter,Klein,Wolf,Schröder,Neumann,Schwarz,Zimmermann,Braun,Krüger,Hofmann,Hartmann,Lange,Schmitt,Werner,Krause,Meier,Lehmann,Schmid,Schulze,Maier,Köhler,Herrmann,König,Walter,Mayer,Huber,Kaiser")
        ),
        Country(
            14, "Francia", "🇫🇷", "Liga Francesa", listOf("Première", "Deuxième", "Troisième", "Quatrième"),
            "Talento joven y velocidad", false,
            l("Étoile,Union,Athlétic,Espérance,Avenir,Jeunesse,Faucons,Loups,Lions,Aigles,Renards,Coqs"),
            l("Albi,Agen,Auch,Tarbes,Pau,Bayonne,Dax,Périgueux,Brive,Tulle,Aurillac,Rodez,Millau,Narbonne,Béziers,Sète,Nîmes,Alès,Orange,Cavaillon,Arles,Martigues,Toulon,Fréjus,Cannes,Antibes,Grasse,Gap,Digne,Annecy,Chambéry,Valence,Montélimar,Vienne,Roanne,Vichy,Moulins,Nevers,Auxerre,Troyes"),
            l("Lucas,Hugo,Louis,Gabriel,Jules,Arthur,Théo,Nathan,Mathis,Enzo,Clément,Maxime,Antoine,Alexandre,Romain,Julien,Nicolas,Thomas,Baptiste,Quentin,Kévin,Florian,Anthony,Mathieu,Valentin,Dylan,Corentin,Adrien,Rémi,Yanis,Karim,Samuel,Ousmane,Moussa,Bastien,Loïc,Sofiane,Axel,Tristan,Léo"),
            l("Martin,Bernard,Dubois,Thomas,Robert,Richard,Petit,Durand,Leroy,Moreau,Simon,Laurent,Lefebvre,Michel,Garcia,David,Bertrand,Roux,Vincent,Fournier,Morel,Girard,André,Mercier,Dupont,Lambert,Bonnet,François,Martinez,Legrand,Garnier,Faure,Rousseau,Blanc,Guérin,Muller,Henry,Roussel,Nicolas,Perrin")
        )
    )

    val all: List<Country> = base + CountriesMore.list

    /** Nombre de la copa nacional de cada país. */
    fun cupName(id: Int): String = "Copa de " + (get(id)?.name ?: "la liga")

    fun get(id: Int): Country? = all.firstOrNull { it.id == id }
    fun flag(id: Int): String = get(id)?.flag ?: ""

    fun clubName(c: Country, place: String, prefix: String): String =
        if (c.suffixStyle) "$place $prefix" else "$prefix $place"
}
