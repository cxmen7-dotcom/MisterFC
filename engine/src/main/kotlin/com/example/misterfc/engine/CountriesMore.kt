package com.example.misterfc.engine

private fun l(s: String): List<String> = s.split(",").map { it.trim() }.filter { it.isNotEmpty() }

/** Países añadidos después (ids 15 a 28). Clubes y jugadores inventados, con nombres y ciudades típicos de cada lugar. */
object CountriesMore {
    val list: List<Country> = listOf(
        Country(
            15, "Países Bajos", "🇳🇱", "Liga Neerlandesa", listOf("Eerste", "Tweede", "Derde", "Vierde"),
            "Fútbol total y mucha cantera", false,
            l("Voorwaarts,Eendracht,Oranje,Zeemeeuwen,Adelaars,Leeuwen,Unitas,Concordia,Sportclub,Wilskracht,Hercules,Olympia"),
            l("Almelo,Apeldoorn,Assen,Breda,Delft,Deventer,Dordrecht,Emmen,Enschede,Gouda,Groningen,Haarlem,Heerenveen,Helmond,Hengelo,Hilversum,Kampen,Leiden,Lelystad,Maastricht,Nijmegen,Oss,Roermond,Roosendaal,Schiedam,Sittard,Spijkenisse,Tilburg,Venlo,Vlaardingen,Waalwijk,Zaandam,Zeist,Zoetermeer,Zutphen,Zwolle,Alkmaar,Amersfoort,Den Helder,Doetinchem,Harderwijk,Katwijk,Veendam,Volendam,Woerden,Purmerend"),
            l("Daan,Sem,Lucas,Milan,Bram,Jesse,Thijs,Ruben,Luuk,Stijn,Niels,Tim,Joris,Kevin,Rick,Jelle,Wouter,Max,Sven,Floris,Gijs,Teun,Mees,Jens,Ties,Koen,Rens,Lars,Dennis,Mitchell,Quinten,Sander,Hugo,Cas,Noud,Tygo,Mark,Bas,Ivar,Joey"),
            l("de Jong,Jansen,de Vries,van den Berg,van Dijk,Bakker,Janssen,Visser,Smit,Meijer,de Boer,Mulder,de Groot,Bos,Vos,Peters,Hendriks,van Leeuwen,Dekker,Brouwer,de Wit,Dijkstra,Smits,de Graaf,van der Meer,van der Linden,Kok,Jacobs,de Haan,Vermeulen,van den Heuvel,van der Veen,van den Broek,de Bruijn,de Bruin,Schouten,van Beek,Willems,van Vliet,Hoekstra")
        ),
        Country(
            16, "Bélgica", "🇧🇪", "Liga Belga", listOf("División Élite", "División Nacional", "Provincial A", "Provincial B"),
            "Generación dorada y mucha técnica", false,
            l("Royal,Racing,Union,Sporting,Cercle,Olympic,Excelsior,Léopards,Lions,Aigles,Étoile,Patria"),
            l("Aalst,Beveren,Brasschaat,Dendermonde,Deinze,Diest,Genk,Geel,Halle,Hasselt,Herentals,Ieper,Kortrijk,Lokeren,Lommel,Mechelen,Mol,Mouscron,Namur,Nivelles,Ostende,Roeselare,Sint-Truiden,Tienen,Tongeren,Turnhout,Verviers,Waregem,Wavre,Zottegem,Arlon,Bastogne,Charleroi,Dinant,Eupen,La Louvière,Liège,Mons,Seraing,Spa,Tournai,Virton,Visé,Ath,Binche"),
            l("Lucas,Noah,Louis,Arthur,Liam,Jules,Adam,Victor,Hugo,Nathan,Thomas,Maxime,Simon,Kevin,Dries,Jonas,Wout,Robbe,Yannick,Brecht,Axel,Mathieu,Loïc,Gilles,Tom,Bram,Jorn,Senne,Steven,Nicolas,Quentin,Romain,Alexis,Anthony,Dylan,Ruben,Elias,Bart,Jens,Pieter"),
            l("Peeters,Janssens,Maes,Jacobs,Mertens,Willems,Claes,Goossens,Wouters,De Smet,Dubois,Lambert,Dupont,Martin,Simon,Laurent,Renard,Leclercq,Lejeune,Hendrickx,De Backer,Hermans,Vermeulen,Michiels,Aerts,Declercq,Van Damme,Stevens,Dumont,Fontaine,Bastin,Collard,Delvaux,Lemaire,Marchal,Pirotte,Thys,Wauters,Vandenberghe,De Wilde")
        ),
        Country(
            17, "Turquía", "🇹🇷", "Liga Turca", listOf("Superliga", "Primera Liga", "Segunda Liga", "Tercera Liga"),
            "Pasión, grada caliente y garra", true,
            l("Spor,Gençlik,Belediyespor,Demirspor,Anadolu,Gücü,Birlik,Yıldız,Atletik,Kartalspor,Aslanspor,Güneş"),
            l("Adapazarı,Afyon,Aksaray,Amasya,Aydın,Balıkesir,Bandırma,Batman,Bolu,Burdur,Çanakkale,Çorum,Denizli,Düzce,Edirne,Elazığ,Erzincan,Erzurum,Eskişehir,Giresun,Isparta,Karabük,Karaman,Kastamonu,Kırıkkale,Kırşehir,Kocaeli,Konya,Kütahya,Malatya,Manisa,Mardin,Muğla,Niğde,Ordu,Osmaniye,Rize,Sakarya,Samsun,Siirt,Sivas,Tekirdağ,Tokat,Trabzon,Uşak,Yalova,Yozgat,Zonguldak"),
            l("Mehmet,Mustafa,Ahmet,Ali,Hasan,Hüseyin,İbrahim,Emre,Burak,Can,Cem,Deniz,Eren,Furkan,Kerem,Oğuz,Onur,Barış,Berkay,Caner,Efe,Gökhan,Halil,İsmail,Kaan,Murat,Okan,Serkan,Tolga,Umut,Volkan,Yusuf,Arda,Batuhan,Selçuk,Uğur,Orhan,Cenk,Hakan,Metin"),
            l("Yılmaz,Kaya,Demir,Şahin,Çelik,Yıldız,Yıldırım,Öztürk,Aydın,Özdemir,Arslan,Doğan,Kılıç,Aslan,Çetin,Kara,Koç,Kurt,Özkan,Şimşek,Polat,Korkmaz,Özer,Çakır,Erdoğan,Akın,Güneş,Aksoy,Avcı,Türk,Bulut,Taş,Tekin,Karaca,Uçar,Bayram,Sezer,Işık,Kaplan,Acar")
        ),
        Country(
            18, "Paraguay", "🇵🇾", "Liga Paraguaya", listOf("Primera", "Intermedia", "Segunda", "Tercera"),
            "Fútbol guaraní y mucha garra", false,
            l("Atlético,Deportivo,Sportivo,Unión,Juventud,Academia,Yacarés,Tapirs,Jaguares,Tucanes,Ñandú,Social"),
            l("Encarnación,Villarrica,Pedro Juan Caballero,Concepción,Caacupé,Coronel Oviedo,Caazapá,San Juan Bautista,Pilar,Luque,Lambaré,Fernando de la Mora,Capiatá,Itauguá,Areguá,Limpio,Mariano Roque Alonso,San Lorenzo,Villa Hayes,Paraguarí,Carapeguá,Ciudad del Este,Hernandarias,Presidente Franco,Minga Guazú,Santa Rita,Curuguaty,Salto del Guairá,San Pedro,Villa Elisa,Ypacaraí,Itá,Yaguarón,Quiindy,Ñemby,Horqueta,Fuerte Olimpo,Filadelfia,Loma Plata,Bella Vista"),
            l("Julio,Carlos,Derlis,Gustavo,Miguel,Óscar,Roberto,Antonio,Cristian,Fabián,Gabriel,Héctor,Iván,Jorge,Luis,Marcelo,Nelson,Pedro,Ramón,Silvio,Víctor,Walter,Arnaldo,Blas,Celso,Diego,Edgar,Fernando,Hugo,Ismael,Jesús,Lorenzo,Marcos,Nicolás,Osvaldo,Pablo,Rubén,Santiago,Tomás,Wilson"),
            l("González,Benítez,Martínez,Giménez,López,Ortiz,Báez,Villalba,Acosta,Rojas,Cardozo,Domínguez,Duarte,Ayala,Aquino,Fernández,Franco,Gómez,Insfrán,Jara,Lezcano,Maidana,Ojeda,Páez,Riveros,Sanabria,Servín,Vera,Zárate,Almada,Bogado,Centurión,Duré,Esquivel,Ferreira,Garcete,Mendoza,Núñez,Ramírez,Torres")
        ),
        Country(
            19, "Venezuela", "🇻🇪", "Liga Venezolana", listOf("Primera", "Segunda", "Tercera", "Cuarta"),
            "La Vinotinto que sigue creciendo", false,
            l("Atlético,Deportivo,Unión,Juventud,Academia,Llaneros,Caciques,Cóndores,Toros,Tigres,Sporting,Estudiantes"),
            l("Barinas,Barquisimeto,Cabimas,Carúpano,Coro,Cumaná,El Tigre,Guanare,Guarenas,Los Teques,Maracay,Maturín,Mérida,Punto Fijo,San Cristóbal,San Fernando,Trujillo,Valera,Valencia,Puerto Cabello,Acarigua,Anaco,Barcelona,Calabozo,Charallave,Ciudad Bolívar,Ciudad Ojeda,El Vigía,La Guaira,Los Guayos,Machiques,Maiquetía,Puerto Ayacucho,Puerto La Cruz,Quíbor,San Carlos,San Felipe,Tinaquillo,Tocuyito,Upata,Villa de Cura,Zaraza,Ocumare,Guacara,Cagua,Turmero"),
            l("José,Luis,Carlos,Jesús,Ángel,Gabriel,Daniel,Eduardo,Jhon,Yeferson,Yangel,Darwin,Josef,Salomón,Tomás,Néstor,Jhonder,Ronald,Wuilker,Junior,Edson,Bryan,Alexander,Rafael,Francisco,Oswaldo,Cristian,Miguel,Arquímedes,Andrés,Jefferson,Luiyi,Brayan,Anderson,Wilker,Renzo,Alexis,Richard,Gleiker,Rómulo"),
            l("Rodríguez,González,Pérez,Hernández,García,Martínez,Ramírez,Torres,Díaz,Rivas,Rojas,Contreras,Mendoza,Moreno,Mora,Soto,Sánchez,Castillo,Ortega,Márquez,Colmenares,Quintero,Peña,Villalobos,Araujo,Salazar,Ledezma,Bello,Cedeño,Rincón,Guerra,Lugo,Maldonado,Osorio,Paredes,Ramos,Rangel,Santana,Zambrano,Gil")
        ),
        Country(
            20, "Bolivia", "🇧🇴", "Liga Boliviana", listOf("Primera", "Nacional B", "Departamental", "Provincial"),
            "Fútbol de altura en el altiplano", false,
            l("Atlético,Deportivo,Unión,Real,Club,Mineros,Cóndores,Llamas,Pumas,Altiplano,Sporting,Academia"),
            l("Cochabamba,Sucre,Tarija,Oruro,Potosí,Trinidad,Cobija,Riberalta,Montero,Warnes,Yacuiba,Villazón,Tupiza,Uyuni,Llallagua,Quillacollo,Sacaba,Villa Tunari,Camiri,Cotoca,Portachuelo,Santa Ana,San Ignacio,Guayaramerín,Rurrenabaque,Achacachi,Copacabana,Viacha,El Alto,Caranavi,Coroico,Huanuni,Colcapirhua,Vinto,Punata,Cliza,Aiquile,Monteagudo,Padilla,Villamontes"),
            l("Marcelo,Carlos,Juan,José,Luis,Diego,Roberto,Rodrigo,Gilbert,Jaime,Ronald,Álex,Henry,Jhasmani,Ramiro,Fabián,Víctor,Mauricio,Boris,Cristian,Erwin,Franz,Gustavo,Héctor,Iván,Jorge,Limberg,Mario,Nelson,Óscar,Pablo,Raúl,Samuel,Tito,Ubaldo,Wálter,Yasmani,Zenón,Alan,Bruno"),
            l("Mamani,Quispe,Condori,Flores,Choque,Gutiérrez,Rojas,Vargas,Fernández,Rodríguez,Mendoza,Torrez,Ramos,Villca,Colque,Apaza,Limachi,Callisaya,Huanca,Cruz,Vásquez,Salvatierra,Suárez,Arce,Paredes,Justiniano,Montaño,Rivero,Terrazas,Zeballos,Antelo,Barba,Cuéllar,Durán,Echalar,Franco,Guzmán,Ibáñez,Moscoso,Ortuño")
        ),
        Country(
            21, "Costa Rica", "🇨🇷", "Liga Costarricense", listOf("Primera", "Liga de Ascenso", "Segunda", "Tercera"),
            "Pura vida y fútbol ordenado", false,
            l("Deportivo,Atlético,Unión,Sporting,Juventud,Municipal,Academia,Guerreros,Tucanes,Jaguares,Ticos,Santos"),
            l("Alajuelita,Atenas,Cañas,Cartago,Escazú,Esparza,Golfito,Grecia,Guápiles,Heredia,Jacó,Liberia,Limón,Naranjo,Nicoya,Orotina,Palmares,Parrita,Puntarenas,Quepos,San Carlos,San Ramón,Santa Cruz,Sarapiquí,Turrialba,Upala,Zarcero,Barva,Belén,Coronado,Desamparados,Flores,Heredia Centro,Matina,Moravia,Paraíso,Pococí,Sabanilla,Siquirres,Tibás"),
            l("José,Luis,Carlos,Jorge,Daniel,Kevin,Bryan,Allen,Joel,Randall,Keylor,Celso,Yeltsin,Francisco,Esteban,Marco,Mauricio,Óscar,Roy,Alexis,Andrey,Brandon,Cristian,David,Elías,Fernando,Gerald,Hernán,Ismael,Johan,Leonel,Manuel,Néstor,Orlando,Pablo,Rolando,Steven,Tomás,Víctor,Warren"),
            l("Rodríguez,Jiménez,Mora,Vargas,Solís,Araya,Salas,Alvarado,Castro,Chaves,Fernández,Gómez,Hernández,Herrera,López,Madrigal,Montero,Morales,Quesada,Ramírez,Rojas,Sánchez,Soto,Umaña,Vega,Zúñiga,Campbell,Calvo,Cubero,Duarte,Gamboa,Granados,Leitón,Navarro,Obando,Porras,Villalobos,Badilla,Cordero,Esquivel")
        ),
        Country(
            22, "Estados Unidos", "🇺🇸", "Liga Estadounidense", listOf("Liga Mayor", "Liga Nacional", "Liga Regional", "Liga Local"),
            "Estadios modernos y mucha ambición", true,
            l("FC,United,Athletic,Rovers,Rangers,SC,City,Wolves,Eagles,Storm,Rush,Blaze"),
            l("Akron,Albany,Austin,Boise,Buffalo,Charleston,Chattanooga,Dayton,Des Moines,Eugene,Fresno,Greenville,Harrisburg,Honolulu,Knoxville,Lansing,Madison,Mobile,Norfolk,Omaha,Peoria,Provo,Reno,Richmond,Rochester,Sacramento,Savannah,Spokane,Tacoma,Toledo,Tulsa,Wichita,Albuquerque,Anchorage,Bakersfield,Birmingham,Boulder,Cedar Rapids,Duluth,El Paso,Fargo,Green Bay,Lexington,Lincoln,Little Rock,Santa Fe,Shreveport"),
            l("Jake,Tyler,Cody,Brandon,Dylan,Austin,Hunter,Logan,Mason,Ethan,Noah,Ryan,Caleb,Jordan,Trevor,Chase,Colton,Derek,Garrett,Jared,Kyle,Lance,Marcus,Nolan,Owen,Preston,Quinn,Reed,Spencer,Travis,Wyatt,Zane,Blake,Carter,Dustin,Evan,Grant,Heath,Jesse,Wade"),
            l("Smith,Johnson,Williams,Brown,Jones,Miller,Davis,Wilson,Anderson,Taylor,Thomas,Moore,Martin,Jackson,Thompson,White,Harris,Clark,Lewis,Robinson,Walker,Young,Allen,King,Wright,Scott,Hill,Green,Adams,Baker,Nelson,Carter,Mitchell,Perez,Roberts,Turner,Phillips,Campbell,Parker,Evans")
        ),
        Country(
            23, "Japón", "🇯🇵", "Liga Japonesa", listOf("Primera", "Segunda", "Tercera", "Regional"),
            "Disciplina, técnica y velocidad", true,
            l("FC,United,Athletic,Sporting,Phoenix,Tigers,Cranes,Wave,Ace,Stars,Victory,Bridge"),
            l("Akita,Aomori,Chiba,Fukui,Fukushima,Gifu,Himeji,Hirosaki,Kagoshima,Kanazawa,Kochi,Kofu,Kumamoto,Kurume,Matsue,Matsumoto,Mito,Miyazaki,Morioka,Nagano,Nagasaki,Nara,Niigata,Oita,Okayama,Saga,Sendai,Shimonoseki,Shizuoka,Takamatsu,Tokushima,Tottori,Toyama,Tsu,Utsunomiya,Wakayama,Yamagata,Yamaguchi,Yokkaichi,Fukuyama,Kurashiki,Toyohashi,Numazu,Iwaki,Tsukuba,Hachinohe"),
            l("Haruto,Yuto,Sota,Riku,Kaito,Takumi,Ren,Daiki,Kenta,Shota,Ryota,Yuki,Hiroki,Koki,Naoki,Taiga,Yuma,Kazuki,Masato,Tatsuya,Satoshi,Kosuke,Yusuke,Takuya,Shun,Akira,Hayato,Junya,Keisuke,Minato,Ryo,Sho,Tomoya,Wataru,Yoshi,Daichi,Eiji,Genki,Hiro,Itsuki"),
            l("Sato,Suzuki,Takahashi,Tanaka,Watanabe,Ito,Yamamoto,Nakamura,Kobayashi,Kato,Yoshida,Yamada,Sasaki,Yamaguchi,Matsumoto,Inoue,Kimura,Hayashi,Shimizu,Yamazaki,Mori,Abe,Ikeda,Hashimoto,Ishikawa,Ogawa,Goto,Okada,Hasegawa,Fujita,Maeda,Murakami,Endo,Aoki,Sakamoto,Nishimura,Fukuda,Ota,Miura,Takeda")
        ),
        Country(
            24, "Corea del Sur", "🇰🇷", "Liga Coreana", listOf("Primera", "Segunda", "Tercera", "Regional"),
            "Intensidad, resistencia y orden", true,
            l("FC,United,Citizen,Dragons,Tigers,Stars,Athletic,Sporting,Phoenix,Hawks,Wings,Horizon"),
            l("Andong,Anyang,Asan,Boryeong,Bucheon,Changwon,Cheonan,Cheongju,Chuncheon,Chungju,Daegu,Gangneung,Gimcheon,Gimhae,Gimpo,Gongju,Gumi,Gunsan,Gwangju,Gwangmyeong,Hwaseong,Iksan,Jecheon,Jeonju,Jinju,Mokpo,Namyangju,Pohang,Pyeongtaek,Sacheon,Sejong,Seosan,Siheung,Sokcho,Suncheon,Suwon,Tongyeong,Wonju,Yangsan,Yeosu,Yongin,Boeun,Hanam,Icheon,Paju,Uijeongbu"),
            l("Min-jun,Seo-jun,Do-yun,Ha-jun,Ji-ho,Joon-woo,Hyun-woo,Sung-min,Dong-hyun,Jae-hyun,Young-ho,Tae-yang,Woo-jin,Ji-hoon,Seung-ho,Min-ho,Kyung-soo,Jin-woo,Hyun-jin,Sang-ho,Chan-yeol,Dae-ho,Gi-bum,Hyeon-seok,In-beom,Jung-woo,Ki-hyun,Mun-hwan,Nam-il,Pil-jae,Sun-woo,Tae-hwan,Un-ho,Yong-seok,Jun-seo,Eun-woo,Si-woo,Ye-jun,Gun-woo,Jae-won"),
            l("Kim,Lee,Park,Choi,Jung,Kang,Cho,Yoon,Jang,Lim,Han,Oh,Seo,Shin,Kwon,Hwang,Ahn,Song,Yoo,Hong,Jeon,Ko,Moon,Yang,Son,Bae,Baek,Heo,Nam,Sim,Noh,Ha,Gwak,Seong,Cha,Ju,Woo,Gu,Min,Na")
        ),
        Country(
            25, "Marruecos", "🇲🇦", "Liga Marroquí", listOf("Primera", "Segunda", "Tercera", "Cuarta"),
            "Fútbol del Atlas con mucha magia", false,
            l("Union,Atlético,Racing,Étoile,Renaissance,Olympique,Espérance,Jeunesse,Lions,Faucons,Sporting,Chabab"),
            l("Agadir,Al Hoceima,Azrou,Beni Mellal,Berkane,Berrechid,Bouznika,El Jadida,Errachidia,Essaouira,Fès,Guelmim,Ifrane,Kénitra,Khémisset,Khénifra,Khouribga,Ksar el Kebir,Larache,Laâyoune,Mohammédia,Nador,Ouarzazate,Oujda,Safi,Salé,Settat,Sidi Kacem,Sidi Slimane,Skhirat,Tanger,Taza,Tétouan,Tiznit,Youssoufia,Zagora,Taroudant,Midelt,Ouezzane,Asilah,Azemmour,Boujdour,Dakhla,Fnideq,Martil"),
            l("Youssef,Mohamed,Ahmed,Omar,Ayoub,Hamza,Karim,Hicham,Rachid,Samir,Yassine,Zakaria,Amine,Bilal,Walid,Mehdi,Soufiane,Achraf,Brahim,Driss,Fouad,Hassan,Ilyas,Jawad,Khalid,Lahcen,Mustapha,Nabil,Othmane,Redouane,Said,Tarik,Younes,Abdelkader,Adil,Anas,Ismail,Marouane,Noureddine,Reda"),
            l("El Amrani,Benali,Alaoui,Idrissi,Bennani,Tazi,Berrada,Lahlou,Fassi,Chraibi,Saidi,Ziani,Haddadi,Belhaj,Amrani,El Idrissi,Bouazza,Chafik,Daoudi,El Fassi,Ghazi,Hakimi,Jabri,Kabbaj,Lamrani,Mansouri,Naciri,Ouazzani,Raji,Sbai,Tahiri,Zahiri,Bouzid,El Alami,Aziz,Cherkaoui,Filali,Hajji,Kettani,Mernissi")
        ),
        Country(
            26, "Nigeria", "🇳🇬", "Liga Nigeriana", listOf("Primera", "Segunda", "Tercera", "Cuarta"),
            "Potencia física y talento puro", true,
            l("United,FC,Stars,Eagles,Warriors,Rovers,Lions,Rangers,Athletic,Sporting,Flames,Titans"),
            l("Abeokuta,Ado-Ekiti,Akure,Asaba,Awka,Bauchi,Benin City,Birnin Kebbi,Calabar,Damaturu,Dutse,Ede,Enugu,Gombe,Gusau,Ibadan,Ife,Ikeja,Ilorin,Jalingo,Jos,Kaduna,Katsina,Lafia,Lokoja,Makurdi,Maiduguri,Minna,Nnewi,Ogbomosho,Okene,Onitsha,Oshogbo,Owerri,Owo,Port Harcourt,Sapele,Sokoto,Umuahia,Uyo,Warri,Yenagoa,Yola,Zaria,Aba,Ikot Ekpene"),
            l("Chinedu,Emeka,Ifeanyi,Obinna,Ikenna,Chukwuemeka,Tunde,Segun,Femi,Kayode,Ade,Bola,Dayo,Sunday,Ahmed,Musa,Ibrahim,Yusuf,Abdul,Victor,Kelechi,Samuel,Daniel,Emmanuel,Godwin,Henry,Isaac,Joseph,Kingsley,Leke,Mathias,Nnamdi,Olamide,Paul,Raphael,Stephen,Taiwo,Uche,Wilfred,Zubair"),
            l("Okafor,Adeyemi,Okonkwo,Balogun,Eze,Ibrahim,Musa,Yusuf,Abubakar,Ogunleye,Adebayo,Nwosu,Obi,Chukwu,Onyeka,Danjuma,Salisu,Lawal,Bello,Aliyu,Ojo,Oladipo,Ayodele,Ekpo,Etim,Udoh,Nnamani,Okoro,Anyanwu,Igwe,Ugwu,Eboh,Agu,Alabi,Fashola,Garba,Hassan,Idowu,Johnson,Kalu")
        ),
        Country(
            27, "Polonia", "🇵🇱", "Liga Polaca", listOf("Ekstra", "Primera", "Segunda", "Tercera"),
            "Orden, garra y balón parado", false,
            l("Sokół,Orzeł,Pogoń,Unia,Wisła,Start,Victoria,Concordia,Sparta,Lech,Błękitni,Zagłębie"),
            l("Bielsko-Biała,Bydgoszcz,Chorzów,Częstochowa,Elbląg,Gliwice,Gniezno,Grudziądz,Jastrzębie,Kalisz,Kielce,Konin,Koszalin,Legnica,Lubin,Mielec,Nowy Sącz,Olsztyn,Opole,Ostrowiec,Piła,Płock,Radom,Rybnik,Rzeszów,Siedlce,Słupsk,Sosnowiec,Stalowa Wola,Tarnów,Tychy,Wałbrzych,Włocławek,Zabrze,Zamość,Zielona Góra,Bełchatów,Chojnice,Gdynia,Łomża,Przemyśl,Suwałki,Tczew,Wodzisław,Ełk,Kołobrzeg,Siemianowice"),
            l("Jakub,Mateusz,Kacper,Michał,Szymon,Filip,Bartosz,Piotr,Paweł,Marcin,Łukasz,Krzysztof,Tomasz,Adam,Dawid,Kamil,Patryk,Damian,Dominik,Maciej,Grzegorz,Sebastian,Rafał,Przemysław,Wojciech,Artur,Karol,Radosław,Sławomir,Konrad,Oskar,Igor,Bartłomiej,Mikołaj,Hubert,Jan,Marek,Robert,Arkadiusz,Norbert"),
            l("Nowak,Kowalski,Wiśniewski,Wójcik,Kowalczyk,Kamiński,Lewandowski,Zieliński,Szymański,Woźniak,Dąbrowski,Kozłowski,Jankowski,Mazur,Kwiatkowski,Krawczyk,Piotrowski,Grabowski,Pawłowski,Michalski,Zając,Król,Wieczorek,Jabłoński,Wróbel,Majewski,Olszewski,Stępień,Malinowski,Jaworski,Adamczyk,Dudek,Nowakowski,Pawlak,Górski,Witkowski,Walczak,Sikora,Baran,Rutkowski")
        ),
        Country(
            28, "Egipto", "🇪🇬", "Liga Egipcia", listOf("Primera", "Segunda", "Tercera", "Cuarta"),
            "Tradición faraónica y fútbol vibrante", false,
            l("Union,Atlético,Sporting,Olympic,Étoile,Jeunesse,Lions,Faucons,Pharaons,Nile,Delta,Academy"),
            l("Alejandría,Asuán,Asiut,Beni Suef,Damanhur,Damieta,Fayún,Ismailía,Kafr el Sheij,Luxor,Mansura,Marsa Matruh,Minya,Port Said,Qena,Sohag,Suez,Tanta,Zagazig,Banha,Beni Mazar,Damietta,El Arish,Hurghada,Idfu,Kom Ombo,Mallawi,Mit Ghamr,Rosetta,Sharm el Sheij,Shibin el Kom,Tahta,Akhmim,Girga,Edfu,Qus,Samalut,Abu Qir,Sidi Salem,Desouk,Belbeis,Abu Kabir,Dairut,El Mahalla,Kafr el Dawwar,Rashid"),
            l("Mohamed,Ahmed,Mahmoud,Mostafa,Omar,Ali,Hassan,Ibrahim,Karim,Tarek,Amr,Hossam,Khaled,Sherif,Walid,Yasser,Ayman,Hany,Islam,Mido,Nader,Osama,Ramy,Sameh,Tamer,Wael,Yehia,Ziad,Abdallah,Essam,Fathy,Gamal,Hazem,Ihab,Kamal,Medhat,Nabil,Reda,Salah,Trezeguet"),
            l("Hassan,Mohamed,Ibrahim,Ali,Mahmoud,Ahmed,Abdelrahman,Salem,Saleh,Farouk,Fathy,Gaber,Hamdy,Ismail,Kamel,Lotfy,Mansour,Nassar,Osman,Rashed,Sayed,Taha,Yousef,Zaki,Abbas,Badawi,Darwish,El Sayed,Fahmy,Ghanem,Helmy,Khalil,Metwally,Naguib,Radwan,Shaker,Soliman,Tawfik,Wahba,Zayed")
        )
    )
}
