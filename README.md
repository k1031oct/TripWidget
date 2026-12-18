# TripWidget

TripWidget is a prototype Android app that imports travel reservation details and transit directions, manages them as an itinerary, and shows the next plan together with the information needed for it in a home-screen widget.

## Main features

- Import from pasted text or from text shared by another app.
- Import from images and PDFs using on-device ML Kit OCR.
- Import from QR codes, with priority given to IATA BCBP boarding-pass data; the original payload is retained and can be displayed again.
- A fixed import flow: choose an entry point, review and correct the extracted details, choose a status (travel, transfer, lodging, or other), then register the item.
- Transfers are grouped into a single journey.
- Data is stored locally only; the app does not use the network.
- A Jetpack Glance widget shows the next upcoming plan.

## Technology

- Kotlin / Jetpack Compose
- ML Kit (on-device OCR and barcode scanning)
- Jetpack Glance (home-screen widget)

## Current status

- versionCode 2 (versionName 1.1)
- Package: `com.aistudio.tripwidget.kxpvqm`
- Prototype stage. Some behavior has not yet been verified on a real device, including live-camera QR reading, OCR accuracy on real images and PDFs, and widget refresh and QR readability on a real home-screen launcher.
