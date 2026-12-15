# APK Toolkit AI — Android Starter

Acesta este un proiect Android real de pornire, cu interfață Jetpack Compose.

## Ce include acum
- aplicație Android nativă;
- import APK prin selectorul Android (Storage Access Framework);
- copierea fișierului importat în spațiul privat al aplicației;
- ecran de module și jurnal local;
- interfață inițială pentru comenzile asistentului;
- GitHub Actions pentru compilare debug și publicarea APK-ului ca artifact.

## Ce NU este implementat încă
JADX/Apktool încorporate, analiză automată completă, AI conectat la un model, compilare APK din proiecte arbitrare, instalare automată sau modificarea jocurilor. Acestea sunt etape ulterioare și trebuie implementate și testate separat.

## Compilare
Necesită Android Studio/Gradle și JDK 17. În GitHub:
1. Încarcă întregul conținut al arhivei într-un repository.
2. Deschide Actions.
3. Rulează `Build Android APK` sau fă push pe `main`.
4. Descarcă artifact-ul `APK-Toolkit-AI-debug`.

Pentru instalarea unui APK debug, Android va cere confirmarea instalării din sursa folosită.

## Limite Android
Aplicația poate accesa fișierele pe care utilizatorul le selectează. Nu poate inspecta/modifica în mod arbitrar datele private ale altor aplicații fără privilegii speciale. Modificările sunt destinate aplicațiilor proprii sau testării autorizate.
