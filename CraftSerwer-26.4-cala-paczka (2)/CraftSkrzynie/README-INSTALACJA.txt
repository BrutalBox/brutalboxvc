CraftSkrzynie — Lekki plugin na skrzynie i klucze (Minecraft 26.4)
====================================================================

1. JAK ZBUDOWAĆ PLUGIN (.jar):
   - W folderze z tymi plikami (gdzie jest pom.xml) uruchom w terminalu:
       mvn package
   - Gotowy plik pluginu pojawi się w: target/CraftSkrzynie-1.0.0.jar
   - Skopiuj go do folderu plugins/ na swoim serwerze Paper/Purpur 26.4 i zrestartuj serwer.

2. JAK POSTAWIĆ SKRZYNIĘ NA SERWERZE (w 10 sekund):
   - Postaw zwykłą skrzynię (lub EnderChest / beczkę) na spawnie.
   - Spójrz na nią i wpisz:
       /skrzynia ustaw zwykla
   - Daj sobie lub graczowi klucz:
       /skrzynia klucz <NickGracza> zwykla 1
   - Kliknij PPM kluczem na skrzynię aby otworzyć, albo LPM aby zobaczyć podgląd dropów z szansami %!

3. PERMISJE LUCKPERMS (opcjonalne, działają od razu):
   - craftskrzynie.use     (domyślnie dla Graczy — otwieranie skrzyń)
   - craftskrzynie.preview (domyślnie dla Graczy — podgląd dropów LPM)
   - craftskrzynie.admin   (dla Admina/Ownera — /skrzynia ustaw, usun, klucz, reload)
