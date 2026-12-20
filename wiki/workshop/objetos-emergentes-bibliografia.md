# Objetos que emergen de la ejecución: bibliografía

2026-12-20. Complementa `comprension-programatica.idea.md` (sección "Zonas de memoria: lo que se midió") y `wiki/plans/emlyn-comprension/camara-relaciones.md`.

## Cómo leer esto

- **Qué se verificó.** Autores, año y venue de cada entrada se cotejaron hoy contra Crossref, OpenAlex o la página del venue. Las excepciones están marcadas **[sin verificar: …]**.
- **Qué no se verificó.** El contenido se releyó hoy solo en CHARDA (texto completo), y en resúmenes o fragmentos de CPDA, OCAtari, DITTANY, ORBS y Laika. El resto de las descripciones sale de lo que conozco de cada trabajo: antes de apoyar una decisión en una de ellas, leer el original.
- **Alcance de "no existe".** Los huecos del final salen de unas quince búsquedas, no de una revisión sistemática.
- **Etiquetas.** *probado* = ya medimos algo equivalente; *no probado*; *contradice* = su resultado va contra algo que suponemos.

## 0. El marco teórico que sostiene la hipótesis

**Simon, "The Architecture of Complexity", Proc. American Philosophical Society, 1962.** [sin verificar: el venue original; Crossref solo devuelve reimpresiones de 1991 y 2012]
Los sistemas complejos que sobreviven son "casi descomponibles": las interacciones dentro de un subsistema son fuertes y rápidas, y entre subsistemas débiles y lentas. Es la formulación más antigua de la hipótesis de Fernando: los objetos aparecen por economía, no por intención. *No probado* como criterio. Para tomar: separar primero por escala de tiempo (por cuadro, por evento, por partido) y agrupar dentro de cada escala. Explicaría por qué la co-ocurrencia no sirve en Manic Miner, que escribe todo en cada cuadro.

**Courtois, *Decomposability: Queueing and Computer System Applications*, Academic Press, 1977.**
Formaliza la casi-descomponibilidad de Simon en matrices estocásticas: bloques diagonales fuertes, resto débil, con cotas de error al agregar. *No probado.* Da una prueba numérica directa sobre la matriz celda×celda de flujo de valores: qué bloques la hacen casi diagonal.

**Parnas, "On the Criteria To Be Used in Decomposing Systems into Modules", CACM, 1972.**
Un módulo esconde una decisión que puede cambiar. Para nosotros: un objeto es el conjunto de celdas cuya representación podría cambiar sin tocar a quien está afuera. Coincide con "cada concepto tiene un solo dueño". *No probado* como medida: cuántos PCs de afuera dependen del formato de un grupo.

**Crutchfield & Young, "Inferring Statistical Complexity", Phys. Rev. Letters, 1989; Shalizi & Crutchfield, "Computational Mechanics: Pattern and Prediction, Structure and Simplicity", J. Statistical Physics, 2001.**
Los *estados causales* son clases de historias que predicen el mismo futuro; la máquina mínima que los usa es la estructura del proceso. Es la versión rigurosa de "la entropía de la ejecución esconde conceptos". *No probado.* Para tomar: dos versiones de celda son la misma variable si, dadas sus historias, predicen los mismos lectores y los mismos valores futuros.

**Hoel, Albantakis & Tononi, "Quantifying causal emergence shows that macro can beat micro", PNAS, 2013; Rosas, Mediano y otros, "Reconciling emergences…", PLOS Computational Biology, 2020.**
Un agrupamiento de variables micro en una macro "emerge" si la dinámica macro es más determinista y menos degenerada (más información efectiva) que la micro. Rosas da criterios calculables desde series de tiempo, sin intervenir. *No probado.* Es el único criterio que encontré que dice cuándo un grupo de celdas merece ser un objeto sin referirse a una vara externa.

**Tononi, McIntosh, Russell & Edelman, "Functional Clustering: Identifying Strongly Interactive Brain Regions in Neuroimaging Data", NeuroImage, 1998** (y Tononi, Sporns & Edelman, PNAS, 1994).
Índice de cluster = integración interna del grupo (correlación total) dividida por la información mutua del grupo con el resto. Un número, sin pesos. *No probado.* Es lo más parecido a "cohesión / acoplamiento" medido sobre valores y no sobre accesos.

## 1. Identificación de objetos en código procedural

**Liu & Wilde, "Identifying objects in a conventional procedural language: an example of data design recovery", Conference on Software Maintenance, 1990.**
Dos reglas: agrupar rutinas por las globales que comparten, y por los tipos de sus parámetros. Señal: rutina×global. *Probado* (es la firma de escritores de lift). Su defecto conocido es el nuestro: una rutina que toca muchas globales funde todo.

**Livadas & Johnson, "A new approach to finding objects in programs", J. Software Maintenance, 1994.**
Agrega una tercera regla, por receptor: lo que la rutina modifica o devuelve. Distingue escribir de leer. *Probado en parte* (lift usa escritores). Para tomar: tratar por separado "quién modifica" y "quién consulta" en vez de sumarlos.

**Canfora, Cimitile & Munro, "An Improved Algorithm for Identifying Objects in Code", Software: Practice and Experience, 1996.**
Grafo bipartito rutina–global. Llaman conexiones *coincidentes y espurias* a las rutinas que unen grupos que deberían estar separados, y las detectan con un índice de cuánto baja la conectividad interna al aceptarlas; a esas rutinas las cortan en vez de usarlas para unir. *No probado.* Es nuestro problema de los pozos con solución de 1996: la inicialización y el gol son rutinas a cortar, no evidencia de unión.

**Yeh, Harris & Reubenstein, "Recovering abstract data types and object instances from a conventional procedural language", WCRE, 1995.**
Separa dos cosas: tipos abstractos (un struct y las rutinas que lo reciben) e instancias (un grupo de globales). *No probado* como distinción. En Emlyn la tabla de entidades es un tipo con N instancias y la cámara es una instancia única: conviene buscarlas con reglas distintas.

**Gall & Klösch, "Finding objects in procedural programs: an alternative approach", WCRE, 1995; Newcomb & Kotik, "Reengineering procedural into object-oriented systems", WCRE, 1995; Cimitile, De Lucia, Di Lucca & Fasolino, "Identifying objects in legacy systems using design metrics", J. Systems and Software, 1999.**
Variantes de la misma época: con conocimiento del dominio, por transformación automática y por métricas de diseño. *Contraste.* Las tres dependen de la fuente o de una persona.

**Lindig & Snelting, "Assessing modular structure of legacy code based on mathematical concept analysis", ICSE, 1997.**
Retículo de conceptos sobre procedimiento×global. Resultado negativo: en Fortran real el retículo no se descompone, casi todo interfiere con todo. *Contradice* la expectativa de que haya una partición limpia. Para tomar: el retículo mide cuánta interferencia hay y dónde, antes de intentar cortar.

**Siff & Reps, "Identifying modules via concept analysis", ICSM, 1997 / IEEE TSE, 1999.**
Análisis de conceptos sobre función×atributo, con atributos negativos ("no usa el campo X"), y particiones del retículo como candidatas a módulo. *No probado.* Lo útil es que devuelve varias particiones válidas y no una sola.

**van Deursen & Kuipers, "Identifying objects using cluster and concept analysis", ICSE, 1999.**
COBOL: compara clustering jerárquico con análisis de conceptos sobre programa×campo. Concluye que el de conceptos es mejor porque un campo puede estar en más de un concepto y porque no depende de una medida de distancia. Antes filtra los programas que usan demasiados campos. *Probado en parte* (nuestro filtro del 5 % es ese filtro). *No probado*: dejar de exigir una partición.

**van Deursen & Moonen, "Type inference for COBOL systems", WCRE, 1998** (y "Understanding COBOL systems using inferred types", IWPC, 1999).
Dos variables tienen el mismo tipo si se comparan o se asignan entre sí; subtipos por asignación. Documentan la *contaminación*: una variable de trabajo reusada une tipos que no tienen relación. *Probado en parte* (def-use). Es nuestro problema de las temporales, y su remedio (subtipos en vez de equivalencia) no lo probamos.

**Sahraoui, Melo, Lounis & Dumont, "Applying concept formation methods to object identification in procedural code", ASE, 1997; Tonella, "Concept analysis for module restructuring", IEEE TSE, 2001.**
Más análisis de conceptos para objetos y módulos; Tonella mide el costo de romper encapsulamiento en cada partición. *No probado.*

**Girard & Koschke, "Finding components in a hierarchy of modules: a step towards architectural understanding", ICSM, 1997.**
Usa dominadores del grafo de llamadas para encontrar componentes. *Probado* (33–61 en Emlyn, 58–82 en Manic Miner). Coincide con lo que vimos: sirve para jerarquía de rutinas, no para datos.

**Eisenbarth, Koschke & Simon, "Locating features in source code", IEEE TSE, 2003; Wilde & Scully, "Software reconnaissance: mapping program features to code", J. Software Maintenance, 1995.**
Ejecutar escenarios con y sin una funcionalidad y comparar qué código corre; Eisenbarth arma un retículo escenario×rutina. *Probado en parte* (tramo confirmado por la grabación). *No probado*: grabaciones elegidas para aislar un evento (un partido con gol y otro sin gol) y restar.

**Ramalingam, Field & Tip, "Aggregate structure identification and its application to program analysis", POPL, 1999.**
Parte un registro COBOL o un rango de memoria en *átomos*: los tramos más chicos que siempre se acceden enteros, por unificación en tiempo casi lineal. *Probado en parte* (no cortar el rango de una instrucción). Para tomar: es el algoritmo exacto de esa regla y no necesita el tope de 64.

**O'Callahan & Jackson, "Lackwit: a program understanding tool based on type inference", ICSE, 1997.**
Inferencia de tipos polimórfica sobre C para saber qué variables comparten representación, es decir, entre cuáles puede fluir un valor. *Probado en parte* (def-use). El polimorfismo evita que una rutina genérica una todo lo que pasa por ella; nuestro def-use no lo tiene.

**Guo, Perkins, McCamant & Ernst, "Dynamic inference of abstract types", ISSTA, 2006.**
Dinámico: dos valores que son operandos de la misma operación (comparación, suma, copia) quedan en el mismo tipo abstracto, por union-find sobre valores, no sobre celdas. Funciona sobre binarios. *No probado*, y es la señal que nos falta: da el *tipo* de una celda (coordenada X, contador, índice de entidad), no su dueño. Con dueño por un lado y tipo por otro sale la tabla: columnas = tipo, filas = instancia.

**Balakrishnan & Reps, "Analyzing memory accesses in x86 executables", CC, 2004; "DIVINE: DIscovering Variables IN Executables", VMCAI, 2007** [sin verificar: el año de DIVINE]**.**
Variables a partir de patrones de acceso estáticos, refinadas iterando análisis de valores con los átomos de Ramalingam. *Probado* en espíritu (lift). Estático y pensado para código compilado.

**Mycroft, "Type-Based Decompilation", ESOP, 1999; Van Emmerik, "Static Single Assignment for Decompilation", tesis, Univ. of Queensland** [sin verificar: el año]**; Chaitin, "Register allocation and spilling via graph coloring", 1982** [verificada solo la reimpresión de 2004]**.**
SSA separa los usos sin relación de un mismo registro; la *web* de Chaitin (definiciones y usos conectados) es la unidad "variable". *Probado* (versión = celda + PC escritor). Para tomar: nuestra versión debería ser la web completa, que une los escritores que alcanzan a un mismo lector; hoy dos PCs que escriben la misma variable cuentan como dos versiones.

**Vanbroekhoven, Janssens, Bruynooghe & Catthoor, "A practical dynamic single assignment transformation", ACM TODAES, 2007.**
Transforma el programa para que cada elemento de memoria se escriba una sola vez en la ejecución. *No probado.* Sobre una traza es trivial y exacto: renombrar cada escritura. Es la forma limpia de las versiones.

**Trabajos sobre binarios compilados (contraste):** Cozzie, Stratton, Xue & King, "Digging for Data Structures", OSDI, 2008 (Laika: aprendizaje bayesiano no supervisado sobre una imagen de memoria); Lin, Zhang & Xu, "Automatic Reverse Engineering of Data Structures from Binary Execution", NDSS, 2010 (REWARDS); Slowinska, Stancescu & Bos, "Howard: a dynamic excavator for reverse engineering data structures", NDSS, 2011; Lee, Avgerinos & Brumley, "TIE", NDSS, 2011; Haller, Slowinska & Bos, "MemPick", WCRE, 2013; Jung & Clark, "DDT", MICRO, 2009; White, "dsOli", ICPC, 2014; Schwartz y otros, "Using Logic Programming to Recover C++ Classes and Methods from Compiled Executables", CCS, 2018 (OOAnalyzer); panorama en Caballero & Lin, "Type Inference on Executables", ACM Computing Surveys, 2016.
Casi todos suponen convenciones de compilador: heap, punteros, marcos de pila, llamadas a biblioteca. Dos sirven igual. Howard deduce arreglos y structs de cómo se deriva una dirección (base + desplazamiento), que es nuestro `(IY-d)`. Laika no supone nada del código y agrupa por parecido bayesiano.

**Chilimbi, Davidson & Larus, "Cache-conscious structure definition", PLDI, 1999.**
Grafo de afinidad entre campos: dos campos son afines si se acceden dentro de una misma ventana corta. Lo usa para partir y reordenar structs. *Probado* (co-ocurrencia por tramos). Viene de optimización de caché, no de comprensión, y por eso no lo teníamos.

**Zhong, Orlovich, Shen & Ding, "Array regrouping and structure splitting using whole-program reference affinity", PLDI, 2004.**
*Afinidad de referencia*: dos datos son afines a distancia k si siempre que se accede a uno se accede al otro a menos de k datos distintos. Variando k sale una jerarquía única, sin umbral de frecuencia. *No probado.* Reemplaza a Jaccard ≥0,3 y a los tramos de 2 cuadros por una definición sin parámetros.

**Sucesores con trazas:** Jin, Liu, Zheng, Cui & Cai, "Functionality-Oriented Microservice Extraction Based on Execution Trace Clustering", ICWS, 2018; Kalia y otros, "Mono2Micro", ESEC/FSE, 2021.
La línea de los noventa siguió como extracción de microservicios: agrupar clases por las trazas de casos de uso. *Probado en parte.* Necesitan casos de uso etiquetados; nosotros tendríamos que sacar los eventos de la traza misma.

## 2. Agrupamiento por teoría de la información

**Tishby, Pereira & Bialek, "The information bottleneck method", arXiv physics/0004057, 2000; Slonim & Tishby, "Agglomerative Information Bottleneck", NIPS, 1999.**
Comprimir X en grupos T conservando la mayor información posible sobre una variable relevante Y. La versión aglomerativa une en cada paso el par que menos información pierde. *No probado.* Con X = versión de celda e Y = tramo de control, la distancia deja de ser una elección.

**Andritsos & Tzerpos, "Information-Theoretic Software Clustering", IEEE TSE, 2005** (algoritmo en Andritsos, Tsaparas, Miller & Sevcik, "LIMBO", EDBT, 2004).
Aplica lo anterior a software: une los artefactos cuya fusión pierde menos información sobre sus atributos, y mezcla atributos estructurales con otros. Tiene un estudio de esquemas de pesos entre atributos, o sea que tampoco se libró del todo de pesarlos. *No probado.* Es el antecedente directo de lo que se propone en (b).

**Dhillon, Mallela & Modha, "Information-theoretic co-clustering", KDD, 2003.**
Agrupa filas y columnas a la vez minimizando la pérdida de información mutua. *No probado.* Para nosotros: celdas y tramos juntos, de modo que salgan los objetos y sus métodos en la misma pasada.

**Mitchell & Mancoridis, "On the automatic modularization of software systems using the Bunch tool", IEEE TSE, 2006; Tzerpos & Holt, "ACDC: an algorithm for comprehension-driven clustering", WCRE, 2000; Anquetil & Lethbridge, "Experiments with clustering as a software remodularization method", WCRE, 1999; Maqbool & Babri, "Hierarchical Clustering for Software Architecture Recovery", IEEE TSE, 2007.**
El canon de la recuperación de arquitectura: búsqueda sobre una función de calidad, patrones (el principal de ACDC es el subgrafo dominado), y comparaciones de atributos y medidas. *Probado* (Louvain y dominadores). Anquetil & Lethbridge concluyen que qué se usa como atributo pesa más que el algoritmo, lo mismo que vimos nosotros.

**Lutz, "Evolving good hierarchical decompositions of complex systems", J. Systems Architecture, 2001.**
Busca descomposiciones jerárquicas que minimizan una longitud de descripción. Es el antecedente de usar MDL para modularizar. *No probado.*

**Allen & Khoshgoftaar, "Measuring coupling and cohesion: an information-theory approach", METRICS, 1999** (y con Chen, METRICS, 2001).
Acoplamiento y cohesión definidos como entropías del grafo de relaciones. *No probado.* Sirven como vara interna cuando no hay vara externa.

**Rosvall & Bergstrom, "Maps of random walks on complex networks reveal community structure", PNAS, 2008.**
Infomap: la mejor partición es la que da la descripción más corta de un paseo aleatorio por el grafo. *No probado.* Va bien con grafos dirigidos de flujo, como nuestro def-use, donde la modularidad de Louvain no distingue dirección.

**Peixoto, "Parsimonious Module Inference in Large Networks", PRL, 2013; "Hierarchical Block Structures and High-Resolution Model Selection in Large Networks", Phys. Rev. X, 2014; "Inferring the mesoscale structure of layered, edge-valued, and time-varying networks", Phys. Rev. E, 2015; Zhang & Peixoto, "Statistical inference of assortative community structures", Phys. Rev. Research, 2020.**
Modelo de bloques estocástico elegido por longitud de descripción mínima: cantidad de grupos y jerarquía salen solas. El de 2015 admite varias capas de aristas sobre los mismos nodos, y una capa que no ayuda a comprimir no influye. *No probado.* Es la base de (b). Hay implementación en graph-tool.

**Kemp, Tenenbaum, Griffiths, Yamada & Ueda, "Learning Systems of Concepts with an Infinite Relational Model", AAAI, 2006.**
Bayesiano no paramétrico: agrupa entidades usando varias relaciones a la vez, sin fijar la cantidad de grupos. *No probado.* Alternativa al anterior con el mismo espíritu.

**Vreeken, van Leeuwen & Siebes, "Krimp: mining itemsets that compress", Data Mining and Knowledge Discovery, 2011; Smets & Vreeken, "Slim: Directly Mining Descriptive Patterns", SDM, 2012.**
De todos los conjuntos de ítems posibles, elegir los que mejor comprimen la base. Sin umbral de soporte. *No probado.* Con transacción = tramo e ítem = celda escrita, los conjuntos elegidos son candidatos a objeto, y un evento raro entra si ahorra bits aunque ocurra tres veces.

**Miettinen & Vreeken, "Model order selection for Boolean matrix factorization", KDD, 2011; "MDL4BMF", ACM TKDD, 2014; Belohlavek & Vychodil, "Discovery of optimal factors in binary data via a novel method of matrix decomposition", J. Computer and System Sciences, 2010.**
Descomponer una matriz binaria en una suma booleana de factores que se pueden solapar, con la cantidad de factores elegida por MDL. Belohlavek & Vychodil prueban que los factores óptimos son conceptos formales: une esta línea con la de Siff & Reps y van Deursen. *No probado.* Ataca directo "lo que cambia en un gol": el gol sale como unión de factores que también aparecen solos en otros eventos.

**Tatti & Vreeken, "The long and the short of it: summarising event sequences with serial episodes", KDD, 2012.**
Lo mismo para secuencias: los episodios que mejor comprimen una secuencia de eventos, con huecos. *No probado.* Para el orden entre escrituras (protocolo de un objeto), que la co-ocurrencia ignora.

**Nevill-Manning & Witten, "Identifying Hierarchical Structure in Sequences: A linear-time algorithm", JAIR, 1997; Larus, "Whole program paths", PLDI, 1999.**
Sequitur infiere una gramática de las repeticiones de una secuencia; Larus lo aplica a la traza de caminos de un programa. *No probado.* Las reglas de la gramática son "métodos" encontrados solo por repetición.

**Cilibrasi & Vitányi, "Clustering by Compression", IEEE Trans. Information Theory, 2005.**
Distancia de compresión normalizada: dos objetos se parecen si comprimirlos juntos cuesta poco más que comprimir uno. *No probado.* Aplicable a las series de valores de dos celdas sin elegir qué relación buscar.

**Ver Steeg & Galstyan, "Discovering Structure in High-Dimensional Data Through Correlation Explanation", NIPS, 2014; Watanabe, "Information Theoretical Analysis of Multivariate Correlation", IBM J. Research and Development, 1960; Kraskov, Stögbauer, Andrzejak & Grassberger, "Hierarchical clustering using mutual information", Europhysics Letters, 2005.**
Correlación total (Watanabe) y dos formas de agrupar con ella. CorEx busca factores latentes que expliquen la mayor parte de la dependencia entre variables. *No probado.* Trabajan sobre valores, no sobre accesos.

**Meilă, "Comparing clusterings — an information based distance", J. Multivariate Analysis, 2007.**
Variación de información: distancia métrica entre dos particiones. *No probado.* Para reemplazar F, que combina pureza y completitud a mano.

**Dunning, "Accurate Methods for the Statistics of Surprise and Coincidence", Computational Linguistics, 1993; Church & Hanks, "Word association norms, mutual information, and lexicography", ACL, 1989.**
La información mutua puntual sobreestima los pares raros; Dunning propone el cociente de verosimilitud G², correcto con conteos chicos. *No probado*, y es la "otra medida" que anotamos para gol y saque: reemplaza Jaccard ≥0,3 con ≥5 coincidencias por una evidencia que vale igual para 3 ocurrencias que para 3000.

**Hindle, Barr, Su, Gabel & Devanbu, "On the naturalness of software", ICSE, 2012.**
El código fuente es repetitivo y predecible como el lenguaje natural, medido con entropía cruzada de n-gramas. *Contraste*: mide el texto, no la ejecución. Lo único aprovechable es la técnica aplicada a la secuencia de PCs para marcar dónde la ejecución se vuelve impredecible.

**Hamou-Lhadj & Lethbridge, "Measuring Various Properties of Execution Traces to Help Build Better Trace Analysis Tools", ICECCS, 2005.**
Métricas de tamaño y repetición de trazas. No confirmé que definan una entropía de traza. *Contraste.*

## 3. Causalidad e información en trazas

**Schreiber, "Measuring Information Transfer", PRL, 2000; Granger, "Investigating Causal Relations by Econometric Models and Cross-spectral Methods", Econometrica, 1969; Lizier, Prokopenko & Zomaya, "Local information transfer as a spatiotemporal filter for complex systems", Phys. Rev. E, 2008.**
Entropía de transferencia: cuánto reduce el pasado de X la incertidumbre sobre el futuro de Y, dado el pasado de Y. La versión local de Lizier dice en qué instante se transfiere. *No probado.* En un programa determinista el def-use ya da la causa exacta de cada valor. Lo que agrega es el flujo por control: una celda que decide si otra se escribe no tiene arista def-use. Sin la traza de registros en las lecturas puede ser el camino para `CAMERA_LEAD`.

**Sugihara y otros, "Detecting Causality in Complex Ecosystems", Science, 2012; Runge y otros, "Detecting and quantifying causal associations in large nonlinear time series datasets", Science Advances, 2019.**
Sugihara muestra que Granger falla en sistemas deterministas acoplados y propone otra prueba; Runge (PCMCI) descarta dependencias indirectas condicionando. *Advertencia* antes de usar Granger sobre celdas.

**Williams & Beer, "Nonnegative Decomposition of Multivariate Information", arXiv 1004.2515, 2010.**
Separa la información que dos fuentes dan sobre un destino en redundante, única y sinérgica. *No probado.* Distinguiría un derivado (`X_BYTE` es redundante con `X`) de un valor que depende de dos entidades (destino de cámara = pelota y adelanto).

**Jonas & Kording, "Could a Neuroscientist Understand a Microprocessor?", PLOS Computational Biology, 2017.**
Simulan un 6502 corriendo Donkey Kong, Space Invaders y Pitfall y le aplican el repertorio de la neurociencia: lesiones, correlaciones, causalidad de Granger, reducción de dimensión. Resultado negativo: encuentran estructura estadística pero no la organización real del procesador. *Contradice* la versión ingenua de la hipótesis. Ellos miran transistores sin saber qué es una instrucción; nosotros tenemos PC, def-use y regiones de control. La lección es que la estadística sola sobre señales crudas no alcanza y que la unidad de análisis decide.

**Ernst, Cockrell, Griswold & Notkin, "Dynamically discovering likely program invariants to support program evolution", ICSE, 1999** (Daikon; versión de revista en IEEE TSE, 2001 [sin verificar]).
Prueba una gramática de invariantes sobre los valores observados en puntos del programa y deja los que nunca fallan. *Probado* (X_BYTE = X>>2, pasos ≤3, destino = pelota − k). Para tomar: su gramática completa y su prueba de confianza estadística. Un invariante entre dos celdas es evidencia fuerte de mismo objeto y se puede medir en bits.

**Ammons, Bodík & Larus, "Mining specifications", POPL, 2002; Yang y otros, "Perracotta: mining temporal API rules from imperfect traces", ICSE, 2006; Lo, Khoo & Liu, "Efficient mining of iterative patterns for software specification discovery", KDD, 2007; Beschastnikh y otros, "Leveraging existing instrumentation to automatically infer invariant-constrained models", ESEC/FSE, 2011.**
Infieren autómatas o reglas temporales ("a A siempre lo sigue B") desde trazas. *No probado.* Dan el protocolo de un objeto: el orden en que se usan sus operaciones, que es lo que haría de `MATCH_STATE` una máquina de estados y no una celda.

**Sherwood, Perelman, Hamerly & Calder, "Automatically characterizing large scale program behavior", ASPLOS, 2002; Sherwood, Sair & Calder, "Phase tracking and prediction", ISCA, 2003; Dhodapkar & Smith, "Managing multi-configuration hardware via dynamic working set analysis", ISCA, 2002; Shen, Zhong & Ding, "Locality phase prediction", ASPLOS, 2004; Reiss, "Dynamic detection and visualization of software phases", WODA, 2005.**
Fases: intervalos con el mismo vector de bloques básicos o el mismo conjunto de trabajo, agrupados sin supervisión. Shen las detecta por cambios en la distancia de reúso y las marca con Sequitur. *Probado en parte* (tramos, tajadas activas). Para tomar: partir la grabación en fases (menú, juego, gol, saque) antes de medir co-ocurrencia. Dentro de una fase rara los eventos dejan de ser raros.

**Korel & Laski, "Dynamic program slicing", Information Processing Letters, 1988; Agrawal & Horgan, "Dynamic program slicing", PLDI, 1990; Zhang & Gupta, "Whole Execution Traces", MICRO, 2004.**
La rebanada dinámica de un valor es todo lo que influyó en él en esa ejecución, por datos y por control. *Probado en parte* (def-use sin control). Dos celdas con rebanadas hacia atrás casi iguales son del mismo objeto; es una medida de parecido que no probamos.

**McCamant & Ernst, "Quantitative information flow as network flow capacity", PLDI, 2008.**
Mide en bits cuánta información puede pasar de una entrada a una salida, como flujo máximo sobre el grafo dinámico de datos. *No probado.* Le pone bits a cada arista def-use: un bit de signo que decide una dirección pesa menos que una copia de 16 bits.

**Ghandour & Maurice, "DITTANY: Strength-Based Dynamic Information Flow Analysis Tool for x86 Binaries", Workshop on Binary Analysis Research, 2022.**
Flujo de información dinámico con fuerza medida por información mutua normalizada entre los valores. *No probado.* Es lo más cercano que encontré a "información mutua entre variables de un programa en ejecución". Está pensado para seguridad.

**Baah, Podgurski & Harrold, "The probabilistic program dependence graph and its application to fault diagnosis", ISSTA, 2008; "Causal inference for statistical fault localization", ISSTA, 2010.**
Grafo de dependencias con probabilidades condicionales estimadas de las ejecuciones; el segundo usa el grafo para descontar confusores. *No probado.* Para tomar: condicionar por el nodo de control padre antes de decir que dos escrituras co-ocurren. El gol y el saque co-ocurren con todo lo que cuelga de la misma rama.

**Lee, Binkley, Feldt, Gold & Yoo, "Causal program dependence analysis", Science of Computer Programming, 2024** (arXiv 2104.09107).
Interviene: corre versiones del programa que cambian el valor producido en un punto y mide con qué frecuencia cambia el comportamiento de los demás. Da una fuerza de dependencia continua, sin análisis estático. *No probado.* Con grabación determinista se puede hacer tal cual.

**Zeller, "Isolating cause-effect chains from computer programs", FSE, 2002; Binkley, Gold, Harman, Islam, Krinke & Yoo, "ORBS: language-independent program slicing", FSE, 2014.**
Zeller compara el estado de memoria de dos corridas y achica la diferencia hasta las variables que causan el efecto. ORBS borra y observa. *No probado.* Dos grabaciones que difieren en un evento dan la cadena de celdas que ese evento mueve, sin estadística.

**van der Aalst, "Object-Centric Process Mining: Dealing with Divergence and Convergence in Event Data", SEFM, 2019.**
Minería de procesos cuando un evento toca varios objetos a la vez. Muestra que forzar una sola noción de caso distorsiona los conteos, y propone registros donde cada evento referencia varios objetos de varios tipos. *Contradice* nuestro planteo de los pozos: el gol no es un grupo mal cortado, es un evento que referencia marcador, pelota y estado.

**Quante & Koschke, "Dynamic object process graphs", CSMR, 2006; Greevy & Ducasse, "Correlating Features and Code Using a Compact Two-Sided Trace Analysis Approach", CSMR, 2005; Cornelissen y otros, "A Systematic Survey of Program Comprehension through Dynamic Analysis", IEEE TSE, 2009.**
Proyectar la traza sobre un objeto para ver su ciclo de vida; correlación entre funcionalidades y código; el panorama del área. *Referencia.* El panorama sirve para confirmar huecos: casi todo supone un programa ya orientado a objetos.

## 4. Juegos retro, código automodificable, 8 bits

**Summerville, Osborn & Mateas, "CHARDA: Causal Hybrid Automata Recovery via Dynamic Analysis", IJCAI, 2017.** (leído hoy)
Reproduce una grabación de Super Mario Bros en un emulador, lee la posición del personaje y aprende un autómata híbrido: segmenta la traza en modos con programación dinámica y penalización BIC o MDL, y busca la causa de cada transición con información mutua puntual normalizada (NPMI) entre la transición y los predicados activos, con umbrales. *No probado.* Es el trabajo más cercano en método y dominio. Segmentación por MDL de la serie de una celda para encontrar sus modos; NPMI para encontrar qué dispara un cambio de `MATCH_STATE`.

**Summerville, Behrooz, Mateas & Jhala, "What Does That ?-Block Do? Learning Latent Causal Affordances From Mario Play Traces", AAAI Workshop, 2017.**
Aprende qué hace cada objeto del juego a partir de eventos observados, con NPMI. *No probado.* Parte de objetos ya identificados en pantalla.

**Osborn, Summerville & Mateas, "Automatic mapping of NES games with Mappy", FDG, 2017; "Automated game design learning", CIG, 2017.**
Instrumentan un emulador de NES para reconstruir mapas y, en el segundo, proponen aprender el diseño completo desde la emulación. *Contraste*: miran la salida de video y la entrada, no la memoria de trabajo.

**Murphy, "The First Level of Super Mario Bros. is Easy with Lexicographic Orderings and Time Travel", SIGBOVIK, 2013; "The glEnd() of Zelda", SIGBOVIK, 2016** [sin verificar: la de 2016 la confirmé solo por la cita en CHARDA]**.**
La de 2013 busca en instantáneas de RAM tuplas de celdas que crecen en orden lexicográfico a lo largo de una partida: encuentra solo ⟨mundo, nivel, pantalla, x⟩. Según CHARDA, la de 2016 busca por experimento qué celdas causan la posición visible de los personajes. *No probado.* La de 2013 es una relación de valor que no tenemos (orden lexicográfico = palabra de varios bytes o jerarquía de contadores) y explicaría reloj y marcador.

**Anand y otros, "Unsupervised State Representation Learning in Atari", NeurIPS, 2019; Delfosse, Blüml, Gregori, Sztwiertnia & Kersting, "OCAtari: Object-Centric Atari 2600 Reinforcement Learning Environments", arXiv 2306.08649, 2023.**
AtariARI anota a mano qué bytes de RAM son qué variable del juego en 22 títulos. OCAtari extrae objetos de la RAM: siguen los objetos en pantalla por visión, correlacionan sus propiedades con cada uno de los 128 bytes y confirman modificando bytes y mirando el cuadro. *Probado en parte* (relación de pantalla). Son una vara externa posible y muestran que el estado del arte es semimanual, con la pantalla como ancla.

**Guzdial, Li & Riedl, "Game Engine Learning from Video", IJCAI, 2017.**
Aprende reglas del motor solo desde el video. *Contraste*: sin acceso al programa.

**Ganesh, Aycock & Biittner, "FrAG: A Framework for the Analysis of Games", IEEE CoG, 2023.**
Marco para análisis dinámico de juegos retro a escala y sin intervención humana. No leí el contenido: solo confirmé que existe y de qué trata. *Para revisar.*

**Anckaert, Madou & De Bosschere, "A Model for Self-Modifying Code", Information Hiding, 2006.**
Grafo de control extendido con estados de código para representar automodificación. *Contraste*: modela el código, no usa las modificaciones como señal de diseño.

**Recompilación estática de 8 bits.** Solo encontré proyectos, no trabajos académicos: recompiladores de Game Boy, Master System y arcade que resuelven saltos calculados con trazas. Ninguno busca estructuras de datos ni objetos. Cifuentes & Gough, "Decompilation of binary programs", Software: Practice and Experience, 1995, sigue siendo la base del flujo de control y nada más.

## (a) Las ideas más prometedoras para los problemas abiertos

1. **Dejar de exigir una partición: factorización booleana con MDL sobre tramo×versión.**
   Ataca "cortar lo que cambia en un gol" y el grupo de 61 celdas. Fuentes: Miettinen & Vreeken, Belohlavek & Vychodil, van Deursen & Kuipers, van der Aalst.
   Medida: tomar la matriz que ya produce `zonas4/tramo.py` (regiones de control × celdas escritas), factorizarla, y ver si el grupo de 61 se parte en factores que coinciden con marcador, pelota, estado, saque y sonido. Vara: pureza de cada factor contra las constantes de la fuente anotada. Los factores son los objetos; los tramos que usan varios son los métodos que colaboran.

2. **Tipos abstractos por interacción de valores, como eje independiente del dueño.**
   Ataca "las indexadas arrastran columnas" y la tabla de entidades. Fuentes: Guo y otros, van Deursen & Moonen, Lackwit.
   Medida: union-find sobre valores que son operandos de la misma operación en la traza. Contar cuántos tipos salen, y si cada columna de la tabla de entidades cae en un tipo y las X de pelota, cámara y destino en el mismo. Riesgo conocido: la contaminación por temporales, que ya sabemos quitar.

3. **G² de Dunning en lugar de Jaccard con umbrales, y fases antes de contar.**
   Ataca los eventos raros (gol, saque, `MATCH_STATE`). Fuentes: Dunning, SimPoint, Shen y otros, CHARDA.
   Medida: recalcular `zonas4/evento.py` con G² y sin los tres umbrales (0,3, 5 coincidencias, 5 %). Ver si gol y saque aparecen sin recurrir al tramo estático, y si Manic Miner sigue en 83/32 o se mueve.

4. **La unidad es la web, no la versión; y la afinidad de referencia en vez de la ventana.**
   Ataca las celdas reusadas y el parámetro del 5 %. Fuentes: Chaitin, Vanbroekhoven, Ramalingam y otros, Zhong y otros.
   Medida: unir las versiones de una celda que alcanzan a un mismo lector y contar webs por celda. `CAMERA_X_PHASE` tiene que dar 2 y las 28 celdas "mixtas" tienen que separarse en temporal + persistente. Después, la jerarquía de afinidad a distancia k sobre webs comparada con los grupos actuales.

5. **Intervenir en lugar de correlacionar.**
   Ataca los pozos por inicialización y `CAMERA_LEAD`. Fuentes: Zeller, Lee y otros (CPDA), OCAtari, Murphy.
   Medida: sobre una grabación, cambiar una celda en un cuadro y comparar el estado posterior con el original. El conjunto de celdas que se mueve es el efecto causal de esa celda. Dos celdas con efectos casi iguales son del mismo objeto; la inicialización no produce efecto y deja de unir. Es la única idea que necesita correr el juego muchas veces.

## (b) Una sola medida que combine las señales sin pesos a mano

**Propuesta: la longitud de descripción de la traza dado el modelo de objetos.**

- **Modelo M:** una asignación de webs a objetos (con solapamiento permitido si se usa la variante de factores) y, por cada región de control, qué objetos toca.
- **Datos D:** todas las observaciones que hoy son señales separadas, cada una como una capa sobre los mismos nodos:
  1. qué webs escribe y lee cada ejecución de cada región de control;
  2. aristas def-use entre webs;
  3. adyacencia de direcciones y rango de una misma instrucción;
  4. aristas de interacción de valores (tipo abstracto);
  5. invariantes encontrados entre pares.
- **Medida:** L(M) + Σ por capa de L(capa | M), en bits. El mejor modelo es el que la minimiza.

Por qué no necesita pesos: cada capa ya está en bits. Una capa que el modelo no ayuda a comprimir aporta una constante y no empuja hacia ningún lado; una capa informativa aporta en proporción a cuánto se comprime. Lo que hoy se ajusta a mano por juego (cuánto vale el def-use en Manic Miner) sale de los datos. La cantidad de objetos también, porque L(M) crece con cada objeto.

Dos formas de calcularla, de menor a mayor esfuerzo:
- **Local y aglomerativa:** para cada par de grupos, ΔL = bits que ahorra unirlos, sumados sobre las capas; unir mientras ΔL > 0. Es LIMBO con regla de parada por MDL en vez de un k elegido. En la capa de co-ocurrencia, ΔL de un par es el G² de la idea 3.
- **Global:** modelo de bloques por capas de Peixoto (2015), con jerarquía anidada. Entrega la jerarquía entera. A confirmar en la documentación de graph-tool qué variantes están disponibles (por capas, con solapamiento, asortativa).

Cómo saber si sirve: los mismos scripts sobre Emlyn y Manic Miner sin tocar nada entre uno y otro. Sirve si las dos F quedan en el nivel de la mejor fila actual de cada juego (74/56 y 85/54) sin un solo parámetro por juego.

Riesgos:
- El modelo de bloques agrupa por *rol equivalente* y no solo por cohesión: puede juntar todas las coordenadas X de todas las entidades. Eso es una columna, no un objeto. Por eso conviene tener la capa 4 separada y leer el resultado como dos ejes.
- Nada de esto se probó sobre trazas de programas. La literatura lo sostiene para grafos y matrices binarias en general.
- El resultado de Lindig & Snelting avisa que puede no haber una estructura limpia que encontrar.

## (c) Lo que no encontré en la literatura

- **Objetos desde la ejecución de ensamblador escrito a mano.** Toda la línea 1 trabaja sobre fuente con nombres, tipos y procedimientos (COBOL, C, Fortran). La de binarios supone compilador. Para código sin convención de llamadas, sin heap y con memoria fija no encontré nada.
- **Información entre celdas de un programa en ejecución para recuperar diseño.** Entropía de transferencia, cuello de botella de información o correlación total aplicadas a variables de programa: solo DITTANY y CPDA, con otro fin (seguridad y localización de fallas), y el resultado negativo de Jonas & Kording.
- **Una teoría que conecte la casi-descomponibilidad de Simon o la emergencia causal de Hoel con clases y métodos.** Los dos lados existen; el puente no.
- **Separar una celda en variables por tiempo de vida, de forma dinámica y con fines de comprensión.** Existe estático (webs, SSA, átomos) y dinámico para optimizar (asignación única dinámica). No para identificar objetos.
- **Eventos que tocan varias entidades, en análisis de programas.** El problema está resuelto conceptualmente en minería de procesos (van der Aalst), no trasladado a trazas de instrucciones.
- **Combinar señales heterogéneas sin pesos, en recuperación de arquitectura.** LIMBO es lo más cercano y también estudia esquemas de pesos. MDL por capas no lo vi aplicado a software.
- **Juegos.** La literatura va de la RAM hacia modelos de comportamiento (CHARDA) o hacia anotaciones semimanuales ancladas en la pantalla (AtariARI, OCAtari). No hay recuperación de clases, ni análisis de código automodificable como señal de diseño, ni una vara pública. Los desensamblados skool anotados que usamos como vara son, hasta donde vi, un recurso que nadie explotó para esto.
