---
title: Geschichte
---

JavaCrypt entstand als Projekt im Seminarfach des Abiturs. Nach Angabe des Autors wurde es 2018 geschrieben und bis zum 1. April 2018 abgeschlossen. Auf GitHub veröffentlicht wurde es erst im November 2023, deshalb stammen die Daten im Verlauf von dort und nicht aus der Entstehungszeit.

## Stationen

| Zeitpunkt | Was passiert ist |
|---|---|
| 2018 | Das Projekt entsteht im Seminarfach des Abiturs (Angabe des Autors: fertig bis 1. April 2018). |
| 19. November 2023 | Erste Veröffentlichung auf GitHub, Version 1.0.4 unter der MIT-Lizenz. Sie bleibt als Tag und Release unverändert erhalten. |
| Juli 2026 | Version 2.0: Maven statt Makefile, Tests auf Linux, Windows und macOS, GPLv3. |
| 7. Dezember 2026 | Version 2.1: Hilfe, Farben, Exit-Codes und wieder die MIT-Lizenz. |
| 7. Dezember 2026 | Version 3.0: neue Verschlüsselung mit AES-GCM und RSA-OAEP, ein dokumentiertes Dateiformat, PEM-Schlüssel und Schutz vor dem Überschreiben. |
| 7. Dezember 2026 | Version 3.0.1: eine Korrektur für sehr große RSA-Schlüssel und eine genauere Spezifikation. |

Die Einzelheiten stehen im [Changelog](../docs/changelog/).

## Was früher anders war

Bis Version 2 wurde jeder Block der Datei einzeln mit RSA und 1024 Bit verschlüsselt, ohne Prüfung der Echtheit. Die Schlüssel wurden als serialisierte Java-Objekte gespeichert. Das war für ein Schulprojekt ein sinnvoller Anfang, aber nicht sicher. Version 3 ersetzt beides. Dateien und Schlüssel der Versionen vor 3 lassen sich mit Version 3 nicht mehr verwenden, dafür gibt es [Version 2.1.0](https://github.com/eskopp/JavaCrypt/releases/tag/v2.1.0).

## Das alte Klassendiagramm

Dieses Diagramm lag bis Juli 2026 im Repository. Es zeigt einen **älteren Stand des Codes** als den, der 2023 veröffentlicht wurde: Klassen und Methoden wie `MyUtils`, `shiftArgs`, `dumpKey` und `getHexString` sowie `Vector` und `Hashtable` gab es im veröffentlichten Code nicht mehr. Es wurde entfernt, weil es nicht mehr zum Code passte. Ein Datum lässt sich aus dem Bild nicht ablesen.

<figure>
  <img src="/img/uml-fruehe-fassung.png" alt="Klassendiagramm einer früheren Fassung von JavaCrypt: MyCryptMain, RunnableInterface, RunnableBase, RunnableFactory, RunnableKeyValueFactory, RunGenKeys, RunEncrypt, RunDecrypt, RunCopy und MyUtils" loading="eager" decoding="async" style="width:100%;height:auto;border:1px solid #d4d4d8;border-radius:6px;">
  <figcaption>Klassendiagramm einer früheren Fassung, so wie es im Repository lag.</figcaption>
</figure>
