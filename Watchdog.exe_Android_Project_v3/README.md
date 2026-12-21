# Watchdog.exe v3.0 — progetto Android

Progetto Android Studio, Kotlin, compatibile da Android 9 (API 28).

## Funzioni
- Servizio foreground con notifica persistente.
- Avvio al riavvio del dispositivo (dopo il primo avvio manuale e secondo le regole del produttore).
- Carico CPU sostenuto e duty-cycle limitato: base 25%, massimo 30%.
- Nessun timer di arresto automatico. Il servizio continua finché l'utente o Android non lo arrestano.
- Riduzione adattiva del carico quando Android segnala temperature elevate; il carico non viene spento dal timer.
- Riserva RAM-obiettivo di 80 MiB.

## Importante
Android può terminare processi o recuperare RAM in qualsiasi momento: gli 80 MiB sono un obiettivo di allocazione, non una garanzia. Il carico CPU consuma batteria e può scaldare il dispositivo. La protezione termica riduce il carico per limitare il rischio di surriscaldamento. Il sistema operativo e le impostazioni del produttore possono limitare l'avvio automatico.

Aprire la cartella in Android Studio e creare l'APK con **Build > Build Bundle(s) / APK(s) > Build APK(s)**.
