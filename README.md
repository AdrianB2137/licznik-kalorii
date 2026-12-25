# Licznik kalorii

[![Android](https://github.com/AdrianB2137/licznik-kalorii/actions/workflows/android.yml/badge.svg)](https://github.com/AdrianB2137/licznik-kalorii/actions/workflows/android.yml)

Aplikacja mobilna na Androida do liczenia kalorii. Pozwala skanować kody kreskowe produktów spożywczych, pobierać ich wartości odżywcze i tworzyć własne posiłki z kilku produktów.

Projekt zaliczeniowy z przedmiotu **Aplikacje mobilne**.

## Funkcje

- **Dziennik dnia**: zjedzone kalorie na tle dziennego celu oraz białko, tłuszcze i węglowodany, z podziałem na posiłki (śniadanie, obiad, kolacja, przekąski). Wpisy można poprawiać, a całą porę posiłku skopiować z poprzedniego dnia.
- **Skanowanie kodów kreskowych**: aparat odczytuje kod EAN produktu, a aplikacja pobiera jego wartości odżywcze z bazy Open Food Facts.
- **Wyszukiwanie produktów** po nazwie, z listą ostatnio dodawanych i ulubionych. Gdy produktu nie ma w telefonie, można go znaleźć po nazwie w Open Food Facts. Często jedzone produkty dodaje się jednym przyciskiem „+”.
- **Własne posiłki**: łączenie kilku produktów (z gramaturą) w jeden posiłek, z automatycznie liczoną sumą kalorii i makroskładników.
- **Statystyki**: wykres kalorii z ostatnich 7 lub 30 dni z linią celu, średnia dzienna kcal i makroskładników oraz liczba dni w normie.
- **Profil i cel**: waga, wzrost, wiek, płeć i poziom aktywności, z których wyliczany jest dzienny cel kalorii (można go zmienić ręcznie).
- **Ciemny motyw i dostępność**: aplikacja bierze motyw z telefonu, a przyciski mają opisy dla TalkBack.

| Dziennik | Dodaj produkt | Szczegóły produktu | Skaner |
|:---:|:---:|:---:|:---:|
| ![Dziennik](docs/screenshots/01-dziennik.png) | ![Dodaj produkt](docs/screenshots/02-dodaj.png) | ![Szczegóły produktu](docs/screenshots/03-szczegoly.png) | ![Skaner](docs/screenshots/04-skaner.png) |
| **Moje posiłki** | **Edycja posiłku** | **Statystyki** | **Profil** |
| ![Moje posiłki](docs/screenshots/05-posilki.png) | ![Edycja posiłku](docs/screenshots/06-nowyposilek.png) | ![Statystyki](docs/screenshots/07-statystyki.png) | ![Profil](docs/screenshots/08-profil.png) |

## Instalacja

### Z pliku APK (bez Android Studio)

1. Na telefonie z Androidem 8.0 lub nowszym otwórz [najnowsze wydanie](https://github.com/AdrianB2137/licznik-kalorii/releases/latest) i pobierz plik `licznik-kalorii-X.Y.Z.apk`.
2. Otwórz pobrany plik. Android zapyta o zgodę na instalację aplikacji z tego źródła (przeglądarki lub menedżera plików): zezwól i wróć do instalacji.
3. Po instalacji uruchom **Licznik kalorii**. Przy pierwszym skanowaniu aplikacja poprosi o dostęp do aparatu.

Do pobierania produktów z Open Food Facts potrzebny jest internet; reszta aplikacji działa offline.

### Z kodu źródłowego (Android Studio)

Zobacz [Uruchomienie z kodu](#uruchomienie-z-kodu).

## Ekrany

Interfejs jest zbudowany z komponentów [Material 3](https://m3.material.io/components).

| # | Ekran | Najważniejsze komponenty |
|---|-------|--------------------------|
| 1 | Dziennik (ekran główny) | Top app bar, Card, Circular / Linear progress indicator, List, Extended FAB, Navigation bar |
| 2 | Dodaj produkt | Search bar, Filter chip, List, Icon button, Extended FAB |
| 3 | Skaner kodu kreskowego | Top app bar, Linear progress indicator, podgląd kamery, Outlined button |
| 4 | Szczegóły produktu | Card, Divider, Outlined text field, Segmented button, Filled button |
| 5 | Moje posiłki | Card, Menu, FAB, Navigation bar |
| 6 | Nowy posiłek | Outlined text field, List, Outlined button, Card, Text button |
| 7 | Profil i dzienny cel | Outlined text field, Segmented button, Exposed dropdown menu, Filled button |
| 8 | Statystyki | Top app bar, Segmented button, Card, wykres słupkowy (Canvas), Navigation bar |

### Przepływ między ekranami

```
1 Dziennik ──„Dodaj”──▶ 2 Dodaj produkt ──„Skanuj kod”──▶ 3 Skaner
                              │                              │
                              └──── klik w produkt ───┐      │ odczytany kod
                                                      ▼      ▼
                                               4 Szczegóły produktu
                                                      │
                               „Dodaj do dziennika” ──┴──▶ 1 Dziennik

5 Moje posiłki ──„+”──▶ 6 Nowy posiłek ──„Dodaj składnik”──▶ 2 (wybór produktu) ──▶ 6

Navigation bar: 1 Dziennik • 5 Posiłki • 8 Statystyki • 7 Profil
```

### Wireframe'y

| | | |
|---|---|---|
| ![Dziennik](docs/wireframes/01-main.png) | ![Dodaj produkt](docs/wireframes/02-produkty.png) | ![Skaner](docs/wireframes/03-skaner.png) |
| ![Szczegóły produktu](docs/wireframes/04-szczegoly.png) | ![Moje posiłki](docs/wireframes/05-posilki.png) | ![Nowy posiłek](docs/wireframes/06-nowyposilek.png) |
| ![Profil](docs/wireframes/07-profil.png) | ![Statystyki](docs/wireframes/08-statystyki.png) | |

## Technologie

| Obszar | Rozwiązanie |
|--------|-------------|
| Język | Kotlin |
| UI | Jetpack Compose + Material 3 |
| Nawigacja | Navigation Compose |
| Aparat | CameraX |
| Skanowanie kodów | ML Kit Barcode Scanning |
| Dane o produktach | [Open Food Facts API](https://openfoodfacts.github.io/openfoodfacts-server/api/) |
| Sieć | Retrofit |
| Baza lokalna | Room |
| Ustawienia profilu | DataStore |
| Architektura | MVVM (ViewModel + StateFlow) |

### Pobieranie produktu po kodzie

```
GET https://world.openfoodfacts.org/api/v2/product/{kod_ean}.json
```

Wyszukiwanie po nazwie korzysta z osobnego serwera:

```
GET https://search.openfoodfacts.org/search?q={nazwa}&langs=pl
```

Z odpowiedzi wykorzystywane są m.in. pola `product_name`, `brands` i `nutriments` (`energy-kcal_100g`, `proteins_100g`, `fat_100g`, `carbohydrates_100g`). Pobrany produkt zapisuje się w lokalnej bazie, żeby przy kolejnym użyciu nie trzeba było łączyć się z internetem.

## Model danych (Room)

| Encja | Pola |
|-------|------|
| `Product` | id, barcode, name, brand, kcal100, protein100, fat100, carbs100, isFavorite |
| `Meal` | id, name |
| `MealIngredient` | mealId, productId, grams |
| `DiaryEntry` | id, date, mealType (śniadanie / obiad / kolacja / przekąska), productId *lub* mealId, grams |

Dane profilu (waga, wzrost, wiek, płeć, aktywność, cel kcal) są w DataStore.

## Plan prac

- [x] Temat projektu
- [x] Wireframe'y ekranów
- [x] Szkielet projektu (Compose, nawigacja, Navigation bar)
- [x] Baza Room i repozytoria
- [x] Ekran dziennika
- [x] Wyszukiwanie i szczegóły produktu
- [x] Skaner kodów (CameraX + ML Kit) i pobieranie z Open Food Facts
- [x] Własne posiłki
- [x] Profil i wyliczanie dziennego celu
- [x] Edycja wpisów, posiłki na ekranie Dodaj produkt, szybkie „+” i kopiowanie posiłku z poprzedniego dnia
- [x] Statystyki
- [x] Wyszukiwanie w Open Food Facts po nazwie
- [x] Ciemny motyw i dostępność, własna ikona
- [x] Automatyczne testy (GitHub Actions) i APK w GitHub Releases

## Uruchomienie z kodu

1. Sklonuj repozytorium: `git clone https://github.com/AdrianB2137/licznik-kalorii.git`.
2. Otwórz folder w Android Studio i poczekaj na synchronizację Gradle.
3. Uruchom konfigurację **app** na emulatorze lub telefonie z Androidem (do skanowania kodów potrzebny jest prawdziwy aparat).

Testy:
- `./gradlew testDebugUnitTest`: testy jednostkowe;
- `./gradlew connectedDebugAndroidTest`: testy bazy i interfejsu na emulatorze lub telefonie.

Oba rodzaje testów uruchamiają się też automatycznie przy każdym PR.

### Wydanie wersji

Gotowy APK powstaje w GitHub Actions (`.github/workflows/release.yml`):

1. Ustaw nową wersję w `versionName` (i zwiększ `versionCode`) w `app/build.gradle.kts`.
2. Wypchnij tag z tą wersją, np. `git tag v1.0.0 && git push origin v1.0.0`.
3. Workflow uruchamia testy, buduje release z R8, podpisuje go i dodaje `licznik-kalorii-1.0.0.apk` do [Releases](https://github.com/AdrianB2137/licznik-kalorii/releases).

Klucz podpisu nie jest w repozytorium. Workflow bierze go z sekretów repozytorium:
- `SIGNING_KEYSTORE_BASE64`: plik `.jks` w base64;
- `SIGNING_STORE_PASSWORD`;
- `SIGNING_KEY_ALIAS`;
- `SIGNING_KEY_PASSWORD`.

Lokalnie podpisany release da się zbudować, wskazując plik z tymi danymi (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`):

```
KEYSTORE_PROPERTIES=/ścieżka/do/keystore.properties ./gradlew assembleRelease
```

## Autor

Adrian Boroń
