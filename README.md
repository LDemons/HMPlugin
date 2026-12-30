# HMPlugin

Plugin de Paper (26.3, Java 25) inspirado en Permadeath, a estilo propio. Cada dia del HM activa mecanicas nuevas que se acumulan con las anteriores. Autor: LDemons / LuckyDemons.

## Base (siempre)

- 3 vidas por jugador. Al perder una sale una animacion de corazon roto (requiere el resource pack, que el plugin envia solo al entrar).
- Al morir todos ven la cabeza del jugador recibiendo un golpe con "Una vida menos" (o "¡Permadeath!" si era la ultima).
- Sin vidas: permadeath y no puede volver a entrar (los op si).
- **Ultima Oportunidad**: item que le devuelve 1 vida a un jugador sin vidas, una sola vez por jugador y solo durante los 5 dias siguientes a su muerte (el item dice hasta cuando sirve). Receta: la cabeza del muerto al centro (queda donde murio); arriba 64 bloques de lapislazuli, corazon del mar y 64 varas de blaze; a los lados disco Pigstep (o un totem) y casco de tortuga; abajo 64 varas de blaze, brujula de recuperacion y 64 bloques de lapislazuli. Click derecho para usarlo: se gasta, se anuncia a todos con un sonido y el jugador ya puede volver a entrar.
- No entrar al server 7 dias seguidos quita 1 vida (una por cada 7 dias); se anuncia al volver.
- Mensajes y sonido de muerte propios, cabeza del jugador al morir, corazones en el tab, menciones en el chat (`@jugador`, `@everyone`) y avisos a Discord.
- En el tab y en el chat cada jugador sale con la cabeza de su skin y un corazon con sus vidas: verde 3, amarillo 2, rojo 1, gris 0.
- Abajo del tab salen los TPS del server y tu ping.
- **Regalitos**: invitados que solo vienen a probar el server. Llevan un regalo en vez del corazon y no afectan a nadie: no tienen vidas, al morir no causan tormenta ni anuncios, nada de lo que hacen cuenta para las stats, no cuentan como jugadores y no le hacen dano a otros jugadores. Pueden jugar los eventos (en Mi Broski y Papa caliente solo con otros regalitos).
- En la lista de servidores del menu de Minecraft: icono del HM, dia actual, jugadores restantes (con vidas) y el ultimo evento de dificultad con hace cuanto fue. Los textos van centrados. Al pasar el raton por el contador de jugadores salen todos con sus vidas. El paquete de recursos del server tambien lleva el icono del HM.
- Participantes: solo cuentan los jugadores de la edicion (el dia 1 se anotan solos los que entran; despues los agrega un OP). Por cada 7 dias seguidos sin entrar pierden 1 vida apenas se cumplen, aunque no vuelvan, y se avisa a Discord. Cuando no queda nadie con vidas, o el dia 81 queda uno solo (el campeon), se avisa a los OP.
- Creditos finales (`/hm creditos`, los lanza un OP): la pantalla se va a negro, suena una cancion para todos y todos pasan a ver una camara que recorre el mundo: 0 0, el lugar donde murio cada caido, el Nether, el End, The Beginning, The Labyrinth y el campeon con fuegos artificiales. Despues de HM salen la inspiracion (Permadeath, de ElRichMC), el host (Palgato) y la ayuda (Pelaoordinario y MrSkeletoon). Con cada toma sale una tarjeta (caidos con dia y como murieron, agrupados por dimension, el campeon, las muertes totales, los creditos y "Infinitas gracias por jugar"), con cortes a negro entre toma y toma. Mientras pasan solo se oye la cancion y no se ven la barra del dia ni los temporizadores. Al terminar cada uno vuelve a donde estaba. Las canciones se ponen en `plugins/HMPlugin/creditos/` (.ogg) y se descargan junto con el pack del plugin al entrar.
- Sin PvP hasta el dia 40 (tampoco con flechas, tridentes, TNT ni pociones malas; las buenas si funcionan).
- **Death Train**: cada muerte desata (o alarga) una tormenta electrica. Dura tantas horas como el dia actual; el dia 25 la cuenta vuelve a 1 h (dia 26 = 2 h) y desde el 50 sube 30 min por dia (dia 50 = 30 min, dia 51 = 1 h). Con tormenta no se puede dormir.
- Portal al End bloqueado hasta el dia 30.

## Dia 1

- Netherite baneada; los bastiones no dan nada de netherite (ni chatarra, ni equipo, ni ancient debris).
- Picar ancient debris crea una TNT que explota a los 2 s.
- Para pasar la noche basta con 1 jugador durmiendo.

## Dia 10

- Mas mobs hostiles en el Overworld y el End: el tope pasa de 70 a 120 (el Nether queda en 70). En el Overworld y el Nether los mobs aparecen mas despacio (no reaparecen al instante al matarlos). Nunca mas de 8 magma cubes ni 12 Sulfur Cubes naturales alrededor de cada jugador.
- Para pasar la noche tienen que dormir al menos 4 jugadores. Si no hay 4 conectados, acostarse igual reinicia el contador de los phantoms.
- Aranas con 1 a 3 efectos aleatorios (Speed III, Fuerza IV, Salto V, Regeneracion IV, Resistencia III, Invisibilidad, Glowing o Caida Lenta).
- Creaking con Fuerza I y Speed I.
- 3% de que salga una arana de cueva al romper una vasija.

## Dia 20

- La noche ya no se puede saltar (dormir solo reinicia el contador de los phantoms).
- KeepInventory.
- Animales pasivos, marinos y aldeanos agresivos (2 de dano); los pigmans se enojan al verte.
- Aranas con 3 a 5 efectos y un esqueleto de clase encima.
- Esqueletos de clase (version facil): Tactico (wither, cota de malla, arco Punch XX, 20 corazones), Infernal (hierro, hacha de hierro Fire Aspect II, 10 corazones), Guerrero (diamante, arco, 10 corazones), Asesino (oro, ballesta Sharpness XX, 20 corazones), Pesadilla (wither, cuero rojo, arco Power X, 20 corazones).
- **Phantom Gigante**: tamano 9 y vida x2.
- Golems, pigmans, ghasts, guardianes, magma cubes, endermans, brujas, wither skeletons, evokers, phantoms, slimes, drowned y blazes no sueltan drops ni experiencia.
- Ancient City con +64 de oro, cofres de Trial Chamber con +1 totem.
- 50% de Bad Omen V (100 min) al matar raiders; el Bad Omen tambien da Weakness.
- Los murcielagos dan ceguera 15 s al golpear.
- Wardens el doble de rapidos.
- Receta: skeleton skull + 8 bloques de oro = manzana de Notch (solo dias 20 a 29).
- Los ravagers tienen 1% de soltar un totem.

## Dia 25

- Durante el Death Train todos los mobs (de todos los mundos) tienen Fuerza I, Speed I y Resistencia I.
- Aranas con 5 efectos.
- Creaking con Fuerza II y Speed III.
- **Giga Slime** (tamano 15, vida x2) y **Giga Magma Cube** (tamano 16).
- **Ghast Demoniaco**: 40-60 de vida y explosiones mas fuertes.
- **Ravager Elite**: Fuerza II, Speed I, 20% de soltar totem.
- **Armadura Infernal** (solo dias 25 a 29): Botas por Ghast Demoniaco (30%), Pechera por Giga Slime chico (20%), Pantalones por Giga Magma Cube chico (20%), Casco por arana de cueva (30%). El set completo da +4 corazones.

## Dia 30

Desde aqui los mobs especiales llevan nombre propio (sale en las muertes).

- Pisar bedrock te lanza por los aires (menos en el Nether y en The Labyrinth).
- Ya no se puede craftear la manzana de Notch con la calavera de esqueleto.
- **Creeper Electrico** (todos los creepers).
- **Pillager Invisible** con ballesta Quick Charge X.
- **Pigman Blindado** (armadura de diamante).
- Murcielagos -> **Blaze Infernal** (Resistencia II). Si ya hay 4 blazes a 64 bloques, no sale nada.
- Calamares -> **Guardian Acuatico** (Speed II). Si ya hay 4 guardianes a 64 bloques, no sale nada.
- Piglins -> **Hoglin Salvaje**.
- **Allay Explosivo**: invisible, el doble de grande, Speed II, TNT en mano; explota al tocarte o al morir.
- **Shulker Explosivo**: sus balas y su muerte dejan TNT (shulker shells al 20%).
- **Ender Creeper** (End): electrico, invisible y esquiva las flechas teletransportandose.
- **Ender Ghast** (End): reemplaza al 1% de los endermans y sale uno al romper cada cristal de los pilares.
- **Permadeath Demon** (el dragon del End, tambien el que se respawnee): 1000 corazones y se cura la mitad. Las torres de obsidiana son de bedrock. Cada 30-90 s suelta 6 TNT (no rompen bloques, lanzan end stone), caen rayos cerca del portal y los cristales de los pilares vuelven a salir a los 1-8 min. Cada 60 s ataca: lluvia de rayos sobre los jugadores, nube verde de 15 s sobre 4 endermans (si mueren dentro, les salta un totem), o vision nocturna de aviso y a los 5 s una nube de Dano II donde estes. Al posarse en el portal suele girar 15 s rodeado de nubes de Dano IV. Su aliento convierte el end stone en bedrock. Con 300 corazones o menos se enfurece: ataca cada 40 s, los rayos tambien hacen dano y la mitad de su aliento es humo de Dano II que quita todos los efectos.
- **Vida celestial** (solo el primer Permadeath Demon): al entrar al End recibes una vida extra (corazon celeste en el tab). Si mueres en el End la pierdes en vez de una vida real: revives en el sitio (titulo de muerte y animacion de un corazon celeste que se rompe) y quedas con Resistencia 100, sin poder morir (el vacio te devuelve a la plataforma), hasta que muere el demonio. Al morir el demonio la vida celestial desaparece para todos.
- Todos los esqueletos tienen clase aleatoria y llevan flechas de Dano II (los wither skeletons del Nether no; solo los jinetes de clase). Las clases se vuelven mas dificiles (todas con 20 corazones): Tactico arco Punch XXX y Power XXV, Infernal hacha de diamante Fire Aspect X, Guerrero diamante con Proteccion IV, Asesino ballesta Sharpness XXV y Speed II, Pesadilla arco Power L.
- **Zombie Jinete**: los zombies salen montados en un caballo zombie.
- Golems con Speed IV, endermans con Fuerza II, silverfish con 5 efectos.
- Totems con 1% de fallo.

## Dia 40

**Jugadores**
- PvP activado.
- Vida maxima -4 corazones.
- Los supervivientes reciben una **Medalla de Superviviente** (la reparte un OP): un totem que nunca falla. Cuenta como uno de los totems que se gastan y no se gasta como totem de relleno.
- Totems con 3% de fallo y gastan 2.
- 5 slots del inventario bloqueados (los libera la **Reliquia del Fin**: 2 shulker shells y un bloque de diamante; las teclas numericas y la F tampoco sirven para sacar los bloqueadores).
- **Super Golden Apple +** (8 lingotes de oro + manzana dorada): Health Boost I 5 min.
- **Hyper Golden Apple +** (8 bloques de oro + manzana dorada): Regeneracion III 30 s, Absorcion III 2 min y +2 corazones permanentes (estos solo una vez por jugador).
- Antorchas no crafteables.
- Ceguera 1 min muy de vez en cuando bajo la lluvia a cielo abierto.
- Dano x4 al pisar magma o al recibir dano de un Sulfur Cube.

**Mundo y loot**
- Generacion de estructuras desactivada (al reiniciar).
- Elytras casi rotas en los End Ships.
- 9 chorus flowers = dragon's breath.
- Shulker shells al 2%; receta Shulker Box -> 2 Shulker Shells.
- Mobs hostiles en las Mushroom Islands.
- Cofres de cobre que explotan al abrirlos (tambien si los abre un Copper Golem).
- Los pandas explotan al estornudar.
- **Modulo de la Muerte**: el 5% de los endermans del Overworld sale como una arana de cueva con un shulker rojo encima y una vagoneta con spawner que tira 4 pociones de Dano Instantaneo IV cada pocos segundos si hay alguien a 32 bloques. La vagoneta es inmortal: aunque mates a la arana y al shulker, sigue ahi tirando pociones.
- Bad Omen al matar raiders: 1 de cada 5 y 10 min.

**Mobs**
- Zombies -> **Vindicator Furioso** (Fuerza I, vida x2).
- Aranas -> aranas de cueva (con esqueleto jinete: **Arana de Cueva Jinete**).
- Vacas, mooshrooms, ovejas, cerdos y pollos -> **Ravager de Granja**.
- Endermans del Nether -> Ender Creepers (nunca mas de 8 creepers alrededor de cada jugador); 10% de **Endermans Hostiles**.
- Creepers con Speed II y Resistencia II; golems con Fuerza I; guardianes con Speed III, Resistencia II y el rayo carga el doble de rapido.
- **Phantom Jinete** (phantom con esqueleto de clase).
- Lobos -> gatos; todo gato u ocelote es un **Gato Supernova** (se anuncia y explota a los 30 s, maximo 2 a la vez).
- **Bruja Imposible**: vida x2, Speed II, pociones de Dano IV, Veneno III o Lentitud V.
- **Demonio Flotante** (75% de los ghasts): su bola da Levitacion y Wither V.
- 5% de **pigmans montados** en cerdo, abeja, ghast, magma cube o **Ultra Ravager** (20% cada uno).
- **Ultra Ravager** (250 corazones, Speed II, Fuerza II, suelta 1 totem) lleva encima a **Carlos el Esclavo** (pigman de 75 corazones con cota de malla completa Proteccion II y espada de madera Empuje X, suelta 32 lingotes de oro) y sobre el a **Jess la Emperatriz** (aldeana de 120 corazones, suelta 2 manzanas doradas).
- **Sulfur Cube Ardiente**: lleva un bloque de magma dentro.
- **Nautilus Zombie Jinete**: zombie nautilus con un drowned encima.
- **Armadillo Acorazado**: 500 de vida; suelta 64 Blaze Rods o 64 bloques de Lapis.
- Conejos con 1 de vida, Speed 50 y 10 de dano.
- Ranas: al comerse un slime sueltan 5 Super Golden Apple +, al comerse un magma cube 5 manzanas de Notch.

### The Beginning
- Aparece el dia 40: un portal flotante escondido en algun lugar del Overworld (a menos de 3000 bloques del centro).
- Antes del dia 50, entrar al portal te mata y se anuncia en el chat.
- Desde el dia 50 se puede entrar. Se cierra durante el Death Train (la lluvia normal no) y saca a todos los que esten dentro.
- El primero en entrar recibe la **Bendicion del Comienzo** (Resistencia II 12 h). El ultimo en entrar recibe la **Maldicion de The Beginning** de mano de un OP (Debilidad y Lentitud 12 h, sin poder tomar leche).
- Mundo de islas de purpur con arboles de sea lantern, islas chicas con spawners, cofres y bloques de Netherite Infernal, y ciudades Ytic (una cada 256x256 bloques).
- Mobs: **Wither Skeleton Rosáceo** (100 de vida, espada de netherite con Filo, Speed III), **Vex Definitivo**
  (calabaza encantada en la cabeza, cristal del End con Filo XV y Empuje XX; solo sale de los spawners de las estructuras),
  **Ender Ghast Definitivo** (150 de vida, explosion de potencia 10; aparece solo por encima de Y 95, mas abajo solo sale
  de spawners) y **Quantum Creeper**
  (invisible, electrico, 100 de vida, su explosion hace x5 de dano: mata casi todo lo que tenga cerca). Maximo 70 mobs en el mundo y 8 a menos de 32 bloques, y no salen en grupo.
- Los spawners de wither de las islas chicas sacan 3 **Mini Withers** (un tercio del tamano, 100 de vida) cada 5 minutos;
  los de las ciudades Ytic, un wither normal cada 15 minutos. Ninguno saca mas mientras quede un wither cerca.
- Los cofres traen loot al abrirlos: diamantes, oro, manzanas doradas, botellas de experiencia, cohetes y a veces un totem,
  repartido en varios montones por el cofre.
  Cada cofre trae al menos 3 objetos distintos.
- El cofre de herramientas de las ciudades Ytic trae herramientas de netherite irrompibles.
- No se pueden vaciar cubetas, no se pueden crear portales y nadie puede ser invisible.
- Picar un bloque de Netherite Infernal con pico suelta un **Bloque de Netherite Infernal**.
- **Armadura de Netherite Infernal** (roja): una pieza de netherite en el centro de la mesa y 4 Bloques de Netherite
  Infernal arriba, abajo y a los lados. Conserva los encantamientos de la pieza. Irrompible; el set completo da +5 corazones
  (en vez de los +4 de la Armadura Infernal) y Resistencia I mientras la lleves puesta.

## Dia 50
- Los totems tienen 5% de probabilidad de fallar.
- **Modo UHC**: durante el Death Train no hay regeneracion natural de vida en ningun mundo.
- Durante el Death Train los mobs tienen Fuerza II, Speed II y Resistencia II.
- El Death Train vuelve a empezar: 30 min por dia (dia 50 = 30 min, dia 51 = 1 h...).
- Los ravagers de las raids ya no sueltan totem.
- Ganar una raid da Hero of the Village solo 5 minutos.
- Romper un bloque quita medio corazon, salvo con herramientas de netherite (las de The Beginning).
- Fundir hierro u oro da pepitas en vez de lingotes.
- Te ahogas 5 veces mas rapido.
- Estar sobre arena de almas da Slowness II.
- Los bloques de magma y el dano de los Sulfur Cube pasan a x8 (el doble que el dia 40).
- Los **Dried Ghast** se convierten en spawners trampa de ghast: se activan con un jugador a 8 bloques y sacan 1 ghast cada 10 minutos.
- Los **Happy Ghast** pasan a ser Ghast (tambien los domados; el arnes se suelta).
- Mucha mas ceguera bajo la lluvia.
- Los mobs hostiles tienen Resistencia al Fuego.
- Las arañas de cueva ya no pueden tener Glowing.
- Los Creepers Electricos pasan a ser **Quantum Creepers** (explosion mas grande y x5 de dano) y el 20% son **Ender Creepers**.
- No se puede recoger lava ni agua con un cubo (los cubos llenos que ya tengas siguen sirviendo).
- De noche, en el Overworld, a veces te da Levitacion de 3 a 20 segundos.
- En el Nether llueven pigmans: de vez en cuando caen de 1 a 3 en tres puntos sobre tu cabeza.
- **Camello de Guerra**: todo camello lleva un **Husk Lancero** (lanza de hierro) y un esqueleto de clase.
- **Giga Phantom**: phantom el doble de grande con 3 efectos al azar (sigue llevando su esqueleto). 1 de cada 100 viene con 4 **Ender Ghasts**.
- Los Gatos Supernova pasan a ser **Gatos Galacticos**: ya no explotan, pero al morir, tras una cuenta atras de 5 s, invocan un mob
  del plugin al azar (incluido un Gato Supernova, un Ultra Ravager, un Gigante, un Wither Skeleton Emperador o el **Permadeath Demon**, un dragon suelto de 1350 de vida que rompe bloques).
- Los pollos pasan a ser Silverfish (en vez de ravagers) y los salmones, **Pufferfish Invulnerables** (como mucho 2 juntos).
- El 1% de los pillagers sale como Evoker.
- Iron Golems con Resistencia II, Vex con Resistencia III y Blazes con 100 corazones.
- Los Drowned llevan tridente y los Vindicators hacha de diamante con Filo V.
- Las abejas hacen 15 corazones de dano.
- Los Shulkers explosivos son invulnerables.
- Los Giga Slimes y Giga Magma Cubes tienen el doble de vida.
- Las aranas de cueva dan Veneno III y Nausea; los escupitajos de llama, Veneno III 30 s, Nausea 10 s y empujan fuerte.
- La Mining Fatigue dura el doble y la leche no la quita.
- Intentar dormir solo tiene un 10% de reiniciar el contador de Phantoms.
- La tarta de calabaza da 5 s de Saturacion. El ojo de arana, la carne podrida, la patata venenosa y el pez globo dejan su efecto para siempre.
- Todos los ravagers del Overworld (los de raids y los que salen de animales de granja) son **Ultra Ravagers**: 250 corazones, Speed II y Fuerza II, sin jinetes. No sueltan nada.
- El 20% de los pigmans salen montados (antes 5%). Los drops del Ultra Ravager, Carlos y Jess bajan al 33%.
- Los osos polares, en vez de pegarte, explotan como un creeper normal.
- **Bacalao de la Muerte**: todo bacalao lleva una espada de madera con Filo L y Empuje C.
- Esqueletos de clase mas fuertes: Guerrero con 50 corazones; Infernal con hacha de diamante Fire Aspect XX y Filo XXV; Asesino con ballesta Filo L; Tactico con arco Punch L y Power XL; Pesadilla con arco Power LX.
- **Wither Skeleton Emperador**: 1 de cada 50 wither skeletons del Nether. 40 corazones, estandarte y armadura de oro, arco con Power C y Punch V. Las flechas no le hacen dano. 50% de soltar una espada de netherite irrompible.
- **Strider Jinete**: todo strider adulto lleva un Piglin Brute encima.
- **Gigantes** en los Plains (1 de cada 250 zombies): 300 corazones, golpes que quitan muchisima vida y sueltan el **Arco de Gigante** (Power X).
- La **Hyper Golden Apple +** pide 8 bloques de oro en cada casilla (64 en total) y la manzana dorada al centro.

## Dia 60
- Los totems gastan 3 y tienen 7% de probabilidad de fallar.
- Ya no se pueden conseguir totems de ninguna forma (ni mobs, ni cofres, ni The Beginning).
- Los cofres de The Beginning ya no traen loot.
- Se pueden craftear las **Elytras de Netherite Infernal**: elytra rodeada de 8 Bloques de Netherite Infernal (conserva sus encantamientos). Cuentan como pechera para el bonus del set de Netherite Infernal.
- Cada 60 minutos jugados en supervivencia te sale un **Wither** encima.
- Los Iron Golems tienen Fuerza IV, Velocidad IV, Resistencia IV y Resistencia al Fuego.
- Salen **Ender Quantum Creepers** a tu alrededor en cualquier bloque y con cualquier luz: explosion enorme (un poco menos que un Gato Supernova).
- Los creepers explotan el doble de rapido.
- Se puede comer una segunda Hyper Golden Apple + (otros +2 corazones).
- La tarta de calabaza es la peor comida del juego: da Dano Instantaneo IV.
- El 50% de los Vindicators (no los que salen de zombies) son **Evokers Acorazados** con Resistencia III.
- Gigantes y Wither Skeleton Emperadores son 4 veces mas comunes, pero no sueltan nada.
- Te ahogas 10 veces mas rapido.
- Todos pierden otros 4 corazones de vida maxima (8 menos en total).
- **Orbe de Vida**: el dia 60, de 16:00 a 00:00, una barra muestra el tiempo que queda para craftearlo (64 de cada material y un corazon del mar; solo se puede durante el contador). Desde el dia 61, quien no lo lleve encima pierde 8 corazones (queda casi sin vida).
- Se bloquean casi todos los slots del inventario (quedan libres 6 de la barra y 1 del inventario). La **Reliquia del Comienzo** los libera todos: Reliquia del Fin al centro, 4 shulker shells en las esquinas y 32 bloques de diamante en cada lado (se gastan los 32). Con solo la Reliquia del Fin se liberan los mismos de antes, salvo la mano izquierda.
- Los mobs ya no tienen Resistencia al Fuego, pero sus armas queman: Fire Aspect II en las de cuerpo a cuerpo y Flame en arcos y ballestas.
- Las perlas de ender tardan el doble en recargar.
- Todos los creepers son **Ender Quantum Creepers**: electricos, invisibles y con una explosion enorme que rompe muchisimo, aunque solo hacen el dano de un creeper electrico normal. Los Quantum Creepers que queden ya no hacen x5 de dano (salvo en The Beginning).
- Romper un bloque quita 8 corazones (no con herramientas de netherite).
- **Snow Golems Hostiles**: el 20% de los mobs hostiles de los biomas nevados.
- Los Vex tienen Fuerza III y 7 de dano; los Endermans, Fuerza X.
- Los Guardianes son Elder Guardians (como mucho 5 juntos).
- Los Drowned hacen el triple de dano.
- El 25% de los Phantoms salen como 4 Ender Ghasts.
- Ya no salen pigmans en el Nether (tampoco la lluvia de pigmans).
- Los Vindicators tienen 5 efectos al azar, como las aranas de cueva.
- Los aldeanos son Vindicators, tambien los que ya existian.
- La arena de almas da Slowness III por 30 s.
- **Ultra Esqueletos**: Guerrero (diamante Proteccion V, arco Power L, 50 corazones), Infernal (hacha Fire Aspect XX y Filo C, 50 corazones), Asesino (ballesta Filo C, Speed IV, 30 corazones), Tactico (arco Punch L y Power CX, 30 corazones), Pesadilla (arco Power CL, 30 corazones), **Demoniaco** (cuero azul, sus flechas explotan, 50 corazones), **Cientifico** (cuero verde, flechas de Lentitud III, Debilidad, Glowing y Veneno III 3 min, 50 corazones) y, 1 de cada 100, **Definitivo** (arco Power XXXMMDCCLXV, Speed II, 200 corazones, no despawnea).

## Dia 70

- Los Hoglins son **Piglin Brutes** y los Glow Squids son **Wardens** (y salen 4 veces menos).
- Las abejas son **Allays Explosivos**, y los Allays sueltan su **TNT Encantada** al morir (antes del 70 no sueltan nada).
- **Creeper Kamikaze**: la mitad de los creepers; muy rapidos, explotan al instante pero flojo. La otra mitad siguen siendo Ender Quantum Creepers.
- Los Wardens le tienen miedo a las campanas: al sonar una, huyen.
- Ancient Cities: manzanas doradas de a 64 y 64 bloques de oro.
- La lluvia ya no da ceguera: ahora da Bad Omen V (10 min).
- Si te quedas AFK 5 minutos te ahogas hasta que te muevas.
- Al intentar dormir, 1% de **pesadilla**: 10 segundos en el Nether.
- Desde la capa 20 hacia abajo se tiene Slow Falling.
- Los cofres tienen 30% de explotar al abrirlos; al abrir cualquier ventana (cofre, horno, mesa...) 20% de que te caiga un rayo.
- Los dias impares tu barra de inventario se invierte (1 <-> 9).
- El fuego no se apaga salvo metiendote al agua o tirandote una botella de agua.
- El sol te quema como a los zombies (el casco te protege y no se gasta).
- Las Ender Pearls hacen el triple de dano al caer.
- Picar da hambre, y los bloques tienen 20% de explotar al romperlos (con Silk Touch no).
- Solo se pueden comer manzanas doradas: lo demas da Veneno y Dano Instantaneo.
- Cada 30 minutos jugados explota una TNT a tus pies y tu experiencia vuelve a 0; cada 10 minutos te cae un yunque (suena 5 segundos antes).
- **Antibombas**: 8 TNT Encantadas alrededor de una mena de esmeralda de pizarra profunda. Llevandola encima, la TNT de cada 30 minutos no explota.
- Algunas noches (10%) llueven slimes medianos durante 1 minuto.
- Muy, muy de vez en cuando, el chunk entero donde estas (del fondo al cielo) se vuelve arena.
- Los bloques de magma dan Wither IV al pisarlos (aunque vayas agachado o con Resistencia al Fuego), y tambien el golpe de un Sulfur Cube, que lleva magma dentro.
- Los gatos y ocelotes son **Creaking Felinos**.
- En el techo del Nether salen ghasts.
- Se puede comer una tercera Hyper Golden Apple + (otros +2 corazones). Ahora se craftea con 1 stack de manzanas doradas al centro rodeado de 8 Plan B Potions de The Labyrinth; la receta de bloques de oro ya no sirve.
- The Beginning tiene el doble de mobs y sus spawners van el doble de rapido.
- Cualquiera de los dos sets infernales (Armadura Infernal o Netherite Infernal) da Fuerza I mientras lo lleves puesto.
- Quien pierde su ultima vida deja un **Maniqui** con su skin, su armadura y lo que tenia en las manos, que ataca a los vivos y nunca desaparece. Tiene la vida de un jugador y al matarlo suelta todo su inventario.
- **The Labyrinth**: en el techo del Nether hay un arco verde que lleva a un laberinto infinito. Muros de 70 de alto y 5 de ancho que solo se rompen picandolos (las explosiones y los pistones no les hacen nada), con un techo invisible encima (no se puede subir ni volar por arriba). Se llega a un gran oasis de unos 200x200 bloques en el centro, con lago y arboles altos, y salidas a los 4 lados; al salir el pasto se va mezclando poco a poco con musgo y tierra hasta quedar en un suelo de piedra, piedra labrada con y sin musgo, grava y escaleras. Hay barriles con loot (casi siempre de 1 stack y medio a 3 stacks y medio de manzanas doradas; los totems que salen son **Totems del Laberinto**, que te salvan aunque esten en el inventario y no en la mano, y se gasta solo ese, no los 2 o 3 del dia; pueden fallar como cualquier totem) y Plan B Potions arrojadizas (Resistencia V 5 s) en algunos callejones sin salida, en campamentos abandonados (fogata apagada, troncos, telaranas y cosas tiradas), y solo se vuelve a casa por los portales verdes que hay al azar (pocos, y siempre a mas de 150 bloques de la muralla del oasis), que tienen un rayo de faro verde hasta el cielo y pasto alrededor como el oasis. Salen sobre todo Arañas Gigantes, y tambien Blazes, Breezes y Armadillos. No se cierra con el Death Train. Dentro siempre es de noche y tienes Speed III. En ninguna sala se puede planear con elytras. Cada sala tiene un barril; el de la Fragua, el Nido y el Cementerio guarda ademas un Escudo Legendario irrompible. Dentro del laberinto los temporizadores del dia 60 y 70 (Wither, TNT, yunque, experiencia y AFK) se quedan quietos hasta salir. Hay telaranas por las paredes, el techo y las esquinas, y puentes de hojas de muralla a muralla, como lianas viejas gigantes, con enredaderas y lianas con bayas colgando. Las murallas mezclan muchos tipos de piedra y algunos tramos estan gastados, con bloques que faltan a trozos, y muy de vez en cuando tienen un agujero para pasar de un pasillo a otro. El suelo no se puede picar ni explotar (salvo las tablas de los puentes). Cada unos 750 bloques hay una sala gigante tematica, del tamano del oasis (unos 250x250), con solo 2 puertas (oeste y este); el suelo de los pasillos se va pareciendo a la sala antes de llegar: la Alcantarilla (canales de agua abajo que se cruzan por parkour sobre pilares, entre torres de ladrillo), el Nido de Arañas (lleno de telarañas, huevos gigantes de lana, agujas de piedra envueltas en capullos, telarañas gigantes de lana en lo alto y el barril sobre un montículo de huesos; salen arañas gigantes), el Jardin Inundado (selva con charcos, arboles gigantes con lianas, raices de mangle y bayas; solo salen Pandas Gigantes, siempre enfermos), el Cementerio (tumbas torcidas, velas y obeliscos alrededor de una torre con escalera de caracol por fuera, rota en los ultimos pisos, spawners de phantoms normales en sus paredes y el barril arriba; salen sobre todo Blazes y Breezes), el Abismo (un vacio de lava que se cruza por un puente de madera delgado y roto, con una isla en el centro y agujas de roca) y la Fragua de los Blazes (zona quemada con lava y fuego y pilares de basalto gigantes, algunos con cascadas de lava; el barril esta arriba de un templo escalonado rodeado de un foso de lava; salen blazes).

## Dia 75

- Todos quedan a 1 vida.
- Los eventos se juntan y son mas comunes (ver Eventos). Antes del 75 nunca hay dos eventos a la vez.

## Dia 80

- Las manzanas doradas normales ya no curan: dan Resistencia IV 30 s (la Super, la Hyper, la Eterna y la de Notch siguen igual).
- **Manzana Eterna**: 1 stack de manzanas doradas al centro, 4 stacks de hielo y 4 Totems del Laberinto. No se gasta al comerla, pero hay que esperar 1 minuto para volver a comerla.
- Dano de caida desde 2 bloques.
- Agarrar experiencia hace medio corazon de dano por orbe.
- El yunque de cada 10 minutos ahora es una estalactita.
- Te ahogas 30 veces mas rapido.
- Al pegarle a un mob, 1% de Fatiga Minera III 5 s.
- Los Iron Golems de las aldeas son **Wardens de Aldea**, enojados con todo lo que tengan cerca.
- Los escudos se rompen al bloquear un golpe de mob (el Escudo Legendario no).
- Delfines y ajolotes son bacalaos; los loros son Vexes y las tortugas Shulkers Explosivos.
- Los creepers dejan al explotar una nube de Wither III y Veneno II de 30 s.
- Las cargas de viento de los Breeze te lanzan unos 30 bloques.
- El **Death Train es para siempre**: tormenta fija, sin regeneracion natural, mobs con efectos y The Beginning cerrado.
- Los Glow Squids (Wardens) son mas comunes.
- Las antorchas hacen dano al tocarlas y las de redstone te prenden fuego.
- Los Vindicators tienen una nube de Hambre de 5 bloques.
- El borde del mundo se cierra el dia 80 de 16:00 a 00:00 (8 horas, como el contador del Orbe de Vida, con su barra arriba) hasta quedar en 1000 x 1000 alrededor del spawn (solo el Overworld).
- Picar piedra o pizarra tiene 5% de romper la herramienta, salvo con Irrompibilidad III.
- Botones y placas de presion hacen 1.000.000 de dano.
- Estar pegado a otro jugador hace dano.
- La pesadilla te lleva a The Beginning en vez del Nether.
- Los bloques de magma y los Sulfur Cubes te prenden fuego.
- El dano por AFK empieza al minuto.
- Golpear a un companero sin querer le quita 1 corazon maximo durante 10 minutos.
- Las flechas y explosiones de los jugadores hacen el triple de dano a otros jugadores.
- Los Armadillos tienen Espinas X.
- Pisar cesped envenena.
- Los Silverfish dejan un rastro de bedrock.
- La barra de hambre solo se llena hasta la mitad.
- En el Overworld el 0,7% de los endermans son Permadeath Demon.

## Logros

Salen en el menu de logros (tecla L), pestana **HM**. Los que adelantan una mecanica estan ocultos hasta el dia en que aparece (se destapan al reiniciar el server ese dia).
- **Oe paren la wea**: ten Hambre, Debilidad y Ceguera a la vez.
- **Duro como la piedra**: sobrevive a 3 explosiones en menos de 1 minuto.
- **Tu jueguito me la pelo**: sobrevive 10 eventos seguidos sin morir.
- **Levántate y anda**: revive a alguien con la Última Oportunidad.
- Desde el dia 20: **Pa los highlights**: mata a un mob hostil mientras estas ciego por un murcielago.
- Desde el dia 30: **Ruleta rusa**: usa 10 totems seguidos sin que falle ninguno. **Plot Armor**: termina la pelea contra el Permadeath Demon sin perder la vida celestial.
- Desde el dia 40: **Ahorro de Espacio**: sobrevive 2 dias seguidos sin tener la Reliquia del Fin ni la del Comienzo. **Ñau**: mata un Gato Supernova antes de que explote.
- Desde el dia 50: **Aaah Oso de mierda**: sobrevive a la explosion de un oso polar. **David y Goliat**: mata a un Gigante.
- Desde el dia 70: **Tour completo**: pisa las 6 salas gigantes de The Labyrinth (el menu muestra cuantas llevas).
- Y algunos logros secretos que no salen en el menu hasta conseguirlos.

## Stats

El plugin va guardando las stats de la edicion en `plugins/HMPlugin/stats.yml` (para armar los HM Awards aparte):
- **Por jugador**: horas jugadas, totems popeados y fallados, cuantos de cada tipo (normal o del Laberinto), dia en que uso su Medalla de Superviviente, dia de su primer totem, eventos jugados, eventos en que murio, corazones perdidos por castigos de eventos, eventos abandonados, mobs matados por tipo y el mas odiado (pillagers, vindicators y evokers cuentan juntos como Illager), muertes, horas de Death Train causadas, km a pie y en elytra, horas en The Beginning y The Labyrinth, logros HM, golpes de fuego amigo y pesadillas.
- **Records**: primer totem, primer y ultimo muerto, ultima primera vida gastada (Iron Man), primeros en el Nether, el End, The Beginning y The Labyrinth, primeros en tener la Reliquia del Fin, la del Comienzo, el Orbe de Vida, la Manzana Eterna y el Escudo Legendario. Solo cuentan jugadores en supervivencia.
- **Eventos**: registro de cada evento que salio (dia, hora de inicio y de fin, de que jugador es, quienes jugaban, quienes murieron y si duro todo su tiempo, se cumplio antes o se paro).
- **Vida celestial**: quienes la perdieron, en orden y con el dia, y quienes la conservaron hasta el final.
- **Muertes**: registro de cada muerte (con el evento si murio durante uno) (fecha, dia, mundo, coordenadas, causa, quien mato, mensaje del juego, su texto de muerte y vidas que le quedaban) y conteo por dia, por mundo, por mob y por evento.

## Eventos

- **Eventos de dificultad**: cambios cortos que salen solos con una tragamonedas arriba en el centro de la pantalla y un cuadro en el chat que explica que hay que hacer; mientras duran hay una barra roja con el tiempo. Cada evento sale una sola vez, en un dia al azar de su rango (no todos los dias hay evento), cuando esten conectados la mayor cantidad de jugadores (de 12:00 a 20:00 una cantidad alta al azar que cambia cada dia, mas de la mitad; de 20:00 a 23:00 la mitad; nunca con menos de 5 conectados; si quedan menos de 10 vivos, el minimo baja: 4 con 9 vivos, 3 con 5, y nunca 1 mientras queden 2 o mas). Los primeros 4 dias no hay eventos (empiezan el dia 5). Quien se desconecta durante un evento y no vuelve en 2 minutos pierde 4 corazones durante 2 horas desde que vuelve a entrar.
- **Recordatorio**: si el evento dura mas de 1 minuto, a los 10 segundos de empezar aparece arriba a la izquierda (con un fundido, sobre fondo oscuro y entre dos lineas rojas) que hace el evento, para no tener que buscarlo en el chat. Con shaders de Iris u OptiFine puede verse arriba en el centro.
- **Si te vas durante un evento** (estabas conectado cuando giro la tragamonedas) y pasas 2 minutos fuera mientras el evento sigue, pierdes 4 corazones por 2 horas al volver. Si el evento acaba antes, no pasa nada.
- **Si mueres durante un evento** (o mientras gira la tragamonedas) te quedas en espectador hasta que termine y despues vuelves donde reapareciste; asi el mismo evento no te mata varias veces. Los eventos sin tiempo fijo (Luna asesina) no te retienen. Tampoco te quitan los corazones de castigo de los eventos que estaban activos: morir ya es castigo.
- **Desde el dia 75** los eventos se repiten y se juntan: 2 tandas al dia de 1 o 2 faciles, 1 mediano y a veces 1 dificil.
- **Faciles**: Al cielo y Downsismo (dias 10-19: 5 min para llegar a la capa 250 o -50 del Overworld y 5 min sin salir de ella, si no 1 corazon por segundo), A volar Bobi (10-19: Levitacion 100 durante 3 s a los 5 s), El coño mio (10-24: 5 min de creepers electricos con 1 de vida que salen a todos a la vez en su posicion, cada vez un poco mas seguido), Baby, I'm preying on you tonight (20-29, y nunca desde el 80 aunque se repitan: mirar a la luna te mata; dura hasta que alguien la mire), Glu glu mamahuevo (20-29: 5 min respirando bajo el agua y ahogandote fuera) Saltar duele (5-24: 3 min en que cada salto quita medio corazon), Terremoto (5-24: 1 min de pantalla temblando y empujones; en las cuevas el techo natural se cae encima y a veces caen estalactitas), Paranoia (5-24: 3 min con Oscuridad) y Ragdoll (5-24: 3 min en que cada golpe de un mob te lanza 5 veces mas lejos).
- **Medianos** (los que pierden corazones maximos los recuperan solos al pasar el tiempo): Desaparicion (30-39: 1 min 30 s; cada 5 s desaparece un tipo de bloque entero, de abajo a arriba, de los 5x5 chunks alrededor de cada jugador), Te veo (30-39: 3 min con un Warden que brilla persiguiendo a cada jugador), Se busca (30-39: a cada uno le toca un mob al azar distinto al de los demas (creeper, esqueleto, enderman, bruja, slime, ahogado, blaze, cubo de magma, ghast, saqueador y, antes del dia 40, zombie o araña) y tiene 20 min para encontrar uno por el mundo y matarlo el mismo, si no -2 corazones durante 1 hora), El coño mio 2 (30-39: 5 min de creepers de 1 de vida como El coño mio; a los 2 min vuelve a girar la ruleta con la segunda parte y los 3 min que quedan los jugadores se cambian de lugar cada 20 s), Punto de encuentro (25-49: 5 min para llegar a 0 0 del Overworld; fuera, 1 corazon por segundo; al acabar gira la ruleta con la segunda parte, ¿Está detrás mío, cierto?: 3 min sin salir de 0 0, ciegos y con creepers alrededor), Shinzo wo Sasageyo! (25-49: un Wither Gigante en el techo del Nether; si sigue vivo a los 15 min, todos -3 corazones hasta el final del dia), Simon dice (25-49: 1 min de ordenes que cada vez salen mas seguido y dan menos tiempo (de 5 s a 3 s para cumplirlas, contados desde que salen) (saltar, agacharse, mirar arriba, romper o poner un bloque, correr, etc.); al cumplirla suena y sale un aviso verde; hay que cumplirlas todas; cada fallo -1 corazon durante 1 hora), Gravedad cero (25-49: 2 min alternando Levitacion y Caida lenta cada 10 s), Papa caliente (25-49: un jugador lleva una TNT encendida en la cabeza que pasa al que golpee; a los 60 s "explota" (solo el efecto y el sonido, sin dano) y quien la tenga pierde 3 corazones durante 1 hora), El suelo es lava (25-49: 3 min; quedarse mas de 2 s en el mismo bloque prende fuego), Junta de vecinos (25-49: 3 min a 20 bloques o mas unos de otros o medio corazon por segundo), Tiempo prestado (25-49: 5 min con un reloj de 60 s que sube 10 s por cada mob que matas; si llega a 0, -4 corazones durante 1 hora) y Lluvia de meteoritos (25-49: 1 min 30 s de meteoritos de distintos tamanos y velocidades que caen cerca de los jugadores del Overworld (los mas grandes explotan mas fuerte), sin aviso de donde caen; explotan con fuego y dejan un crater de magma, netherrack y obsidiana; 10 s antes del final cae uno gigantesco cerca de un jugador al azar, con una explosion el triple de fuerte; nunca caen cerca de cofres, hornos o barriles), Sakasama no sekai (25-49: 5 min en que curarte te hace dano (regeneracion, manzanas doradas, pociones) y recibir dano te cura (caidas, golpes de mobs); la Regeneracion se convierte en dano de golpe aunque tengas la vida llena (manzana dorada: 2 corazones) y la Absorcion no se da; el vacio y las muertes instantaneas no se invierten).
- **Eventos de jugadores** (la tragamonedas cae en la cabeza del jugador): Lluvia acida de Palgato (5-24: 10 min de tormenta en el Overworld; bajo la lluvia, medio corazon por segundo), Enfermedades de Eledimins (25-49: 10 min; al empezar y cada 2 min y medio te da una enfermedad al azar, hasta 4, cada una con su color en el chat: Gripe (Debilidad y estornudos que te hacen soltar lo de la mano), Hipo (saltos sin querer), Artritis (Lentitud y Fatiga minera), Fiebre (Debilidad y a veces te prendes fuego), Anemia (Hambre), Esquizofrenia (ves mobs que solo ves tu y desaparecen al instante o justo antes de tocarte, y oyes ruidos de mobs), Meningitis (girar la camara muy rapido duele), Miopia (solo ves 4 chunks), Cancer (dano cada 30 s), Enanismo (mides 1 bloque), Hidrofobia (el agua y la lluvia hacen dano), Osteoporosis (dano de caida x3), Hipotermia (te congelas salvo cerca de fuego, lava o fogata), Dislexia (lees el chat con las letras revueltas), Fotofobia (al sol: Oscuridad y Lentitud), Sordera (no oyes nada), Asma (correr te gasta el aire y se recupera quieto), Hemofilia (cada golpe te hace sangrar 5 s), Obesidad (mas grande, lento y con menos salto; por huecos de 2 bloques pasas agachado y muy despacio) o Hiperactividad (quieto mas de 3 s te hace dano, y a veces se te cambia la casilla de la barra)) y Loot x3 de Pelaoordinario (50-80: 20 min con el triple de loot en los cofres de The Beginning, tambien desde el dia 60, y The Beginning abierto aunque haya Death Train; a cambio, ahi los cofres pueden explotar al abrirlos, los creepers son 3 veces mas rapidos, los ghasts 3 veces mas grandes, los withers estan boca abajo, los vex pasan a ser abejas enojadas y los wither skeletons huyen de los creepers; el evento no dice los cambios hasta los 10 min, cuando se revelan en el chat y en el recordatorio) Lluvia de peces globo de Rar_in_black (5-24: 3 min con peces globo inflados cayendo del cielo alrededor de cada uno; si te tocan te envenenan), Pasos de plomo de Tuskaxetes12 (25-49: 10 min en que caminar quita medio corazon por segundo, salvo agachado) y Dieta estricta de Maxi (25-49: 10 min; a cada uno le toca una dieta (celiaca: sin pan ni galletas; proteica: solo carne y pescado; vegetariana: sin carne ni pescado; blanda: solo tarta, sopas y miel; liquida: solo miel) y comer algo fuera de ella quita 2 corazones; no sale desde el dia 70, cuando casi toda comida ya hace dano).
- **Dificiles**: Dimensiones toxicas (50-69, y no se repite desde el 75: 20 min; tienen 5 min para salir del Overworld, el Nether y el End (a The Beginning o The Labyrinth, que quedan abiertos aunque haya Death Train) y despues 1 corazon por segundo si siguen en ellas), in extrema res (50-80, solo si ya mataron al dragon del End: todos aparecen en un lugar al azar de The Beginning; su portal los lleva a un lugar al azar del End, lejos de la isla central (1000-2000 bloques), el portal de salida del End a un lugar al azar del Nether y de ahi vuelven al Overworld por un portal del Nether; cada 5 min se vuelve toxica (1 corazon por segundo) una dimension: The Beginning, el End y el Nether, y se avisa en el chat 1 minuto antes y al pasar; la barra de arriba muestra los 20 min del evento; acaba cuando todos estan en el Overworld o a los 20 min), Mugen (50-80: 10 min con todos los mobs invulnerables), Mariposas Electricas (50-80: 3 min; a cada jugador le salen vex (hasta 4 cerca) y cada golpe de uno llama un rayo sobre ti), Mi Broski (50-80: 3 min compartiendo vida, hambre y efectos con otro jugador al azar (de a 3 si sobra uno); si uno muere, mueren todos; arriba sale la cabeza de con quien compartes) y Fast Forward (60-80: 5 min con los temporizadores (Wither, TNT, yunque, experiencia y AFK) 10 veces mas rapidos).

## Comandos

- `/hm` (alias `/permadeath`; tambien desde la consola, salvo los que necesitan estar en el juego): `items`, `day`, `awake`, `mensaje`, `lives`, `resetlives`, `addlife <jugador>` y `removelife <jugador>` (OP: dan o quitan una vida, tambien a desconectados; quitar la ultima lo expulsa y no puede volver a entrar), `reducestorm`, `resethealth`, `finalmsg <jugador> [caso] <texto|borrar>` (OP: texto que sale al perder la ultima vida; con caso, solo si muere asi: `segundo` (queda un solo vivo), `totem` (le fallo), el id de cualquier mob (`creeper`, `ghast`, `ravager`...), `esqueleto` (cualquiera), una causa (`caida`, `lava`, `fuego`, `ahogado`, `vacio`, `explosion`...) o `arco` (muere tensando arco o ballesta); un texto por caso), `beginning [tp|bendicion <jugador>|maldicion <jugador>]` (OP: donde esta el portal a The Beginning y si esta abierto; con `tp` te lleva; `bendicion`/`maldicion` las dan a un jugador), `labyrinth [tp|entrar]` (OP: donde esta el arco a The Labyrinth; `tp` te lleva al arco, `entrar` al oasis), `evento [nombre|parar|lista]` (OP: `lista` muestra todos los eventos, tachados los que ya salieron; sin eso, lanza un evento al azar o ese, o acaba los activos y la tragamonedas que este girando), `infernal` (OP: herramientas de netherite irrompibles y las dos armaduras infernales completas), `corazones quitar <jugador> <cantidad> [horas]` (OP: quita corazones maximos a un conectado, sin bajar de 1; sin horas, hasta que se devuelvan), `corazones [jugador]` (OP: devuelve los corazones quitados por comando o por eventos y cura), `medallas [cantidad]` (OP: Medallas de Superviviente para repartir; sin cantidad, una por jugador conectado con vidas), `probar <slimes|arena|modulo>` (OP: lluvia de slimes (dia 70+), chunk a arena o Modulo de la Muerte), `stats` (OP: guarda ya las stats en `stats.yml`; si no, se guardan cada 5 min), `participantes [add|quitar <jugador>]` (OP: lista de jugadores de la edicion con sus vidas, o agrega/quita uno), `creditos [prueba] [cancion]` / `creditos parar` (OP: lanza los creditos finales con esa cancion, por defecto `luna`; `prueba` los muestra con 10 jugadores inventados y cuenta atras; `parar` los corta y devuelve a todos), `timers` (cuanto falta para el Wither, la TNT, la experiencia y el AFK; `timers on` lo muestra a la derecha con iconos animados, `timers off` lo quita).
- `/hmreload` (alias `/hmr`), permiso `hmplugin.reload`.
