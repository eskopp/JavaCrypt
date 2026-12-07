---
title: JavaCrypt
layout: hextra-home
---

{{< hextra/hero-badge link="geschichte/" >}}
  <span>Ein Schulprojekt von 2018, neu aufgebaut</span>
  {{< icon name="arrow-circle-right" attributes="height=14" >}}
{{< /hextra/hero-badge >}}

<div class="hx:mt-6 hx:mb-6">
{{< hextra/hero-headline >}}
  Dateien mit AES-GCM und RSA&nbsp;<br class="hx:sm:block hx:hidden" />verschlüsseln
{{< /hextra/hero-headline >}}
</div>

<div class="hx:mb-12">
{{< hextra/hero-subtitle >}}
  JavaCrypt ist ein kleines Kommandozeilenprogramm in Java, ganz ohne Abhängigkeiten.&nbsp;<br class="hx:sm:block hx:hidden" />Eine Demo aus dem Seminarfach, kein geprüftes Sicherheitswerkzeug.
{{< /hextra/hero-subtitle >}}
</div>

<div class="hx:mb-6">
{{< hextra/hero-button text="Dokumentation lesen" link="docs/" >}}
{{< hextra/hero-button text="Download" link="https://github.com/eskopp/JavaCrypt/releases/latest" style="background:transparent;color:inherit;border:1px solid currentColor;" >}}
</div>

<div class="hx:mt-6"></div>

{{< hextra/feature-grid >}}
  {{< hextra/feature-card
    title="Hybride Verschlüsselung"
    subtitle="Jede Datei bekommt einen neuen zufälligen AES-256-Schlüssel. Den verpackt RSA-OAEP mit dem öffentlichen Schlüssel, die Daten verschlüsselt AES-GCM in Blöcken von 64 KiB."
    link="docs/format/"
  >}}
  {{< hextra/feature-card
    title="Manipulation wird erkannt"
    subtitle="Abgeschnittene, verlängerte, vertauschte oder veränderte Dateien werden abgelehnt. Bei einem Fehler bleibt keine halbe Ausgabedatei zurück."
    link="docs/format/"
  >}}
  {{< hextra/feature-card
    title="Offenes Dateiformat"
    subtitle="Das Format ist so genau beschrieben, dass sich eine zweite Implementierung danach bauen lässt. Beispieldateien dienen als Testdaten."
    link="docs/format/"
  >}}
  {{< hextra/feature-card
    title="Keine Abhängigkeiten"
    subtitle="Alles kommt aus der Java-Standardbibliothek. Gebaut wird mit Maven oder allein mit dem JDK, ab Java 17."
    link="docs/usage/"
  >}}
  {{< hextra/feature-card
    title="Schlüssel als PEM"
    subtitle="Schlüsselpaare sind Standard-PEM-Dateien (PKCS#8 und X.509). Andere Werkzeuge wie openssl können sie lesen."
    link="docs/usage/"
  >}}
  {{< hextra/feature-card
    title="Ältere Dateien bleiben lesbar"
    subtitle="Jede künftige Version soll Dateien aller früheren Formate entschlüsseln können. Feste Testdateien prüfen das bei jedem Build."
    link="docs/architecture/"
  >}}
{{< /hextra/feature-grid >}}

<h2 id="schnellstart" style="font-size:1.875rem;line-height:2.25rem;font-weight:700;margin:3.5rem 0 1.5rem;">Schnellstart</h2>

```bash
java -jar JavaCrypt.jar -genkeys priv.key pub.key
java -jar JavaCrypt.jar -encrypt pub.key geheim.txt geheim.enc
java -jar JavaCrypt.jar -decrypt priv.key geheim.enc geheim.txt
```

Das Jar gibt es auf der [Seite der Releases](https://github.com/eskopp/JavaCrypt/releases/latest). Alle Befehle, Optionen und Beispiele stehen in der [Anleitung](docs/usage/).

{{< callout type="warning" >}}
JavaCrypt ist eine Demo und wurde von niemandem unabhängig geprüft. Es ist nicht dafür gedacht, echte Daten zu schützen. Die bekannten Grenzen stehen unter [Security](docs/security/).
{{< /callout >}}
