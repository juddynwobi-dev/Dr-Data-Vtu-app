# Dr Data (v6.0.0) — Customer Presentation & Overview Guide

This document helps you clearly explain **Dr Data**, how it works, and the engineering behind it when presenting to customers, partners, or prospective clients.

---

## 1. Elevator Pitch (Ready to Say Out Loud)

> "I built **Dr Data** from the ground up as a complete VTU and bill-payment platform — with both a native Android app and a web version. Users can sign up securely, fund their wallet automatically through dedicated bank transfer accounts (either instant one-time accounts or a permanent personal account), and buy airtime, data, exam PINs, and electricity tokens for all major Nigerian providers. Every transaction is protected by a personal transaction PIN, automatic carrier detection, instant receipts, and real-time balance updates so payments are fast and reliable."

---

## 2. Short Version (For WhatsApp, Bio, or Quick Intros)

> "Dr Data is a fast, secure VTU and bill-payment platform I built for Android and Web. Fund your wallet automatically via bank transfer and pay for MTN, Airtel, GLO, 9mobile, exam PINs (WAEC, NECO, JAMB, NABTEB), and electricity bills across Nigeria — with PIN-protected transactions and instant receipts."

---

## 3. Key Highlights (How to Explain What You Built)

- **Native Android App + Web Version**
  - Android app built with **Kotlin** and **Jetpack Compose** using **Material 3** design for smooth performance and modern layouts.
  - Companion responsive web app built with **React** and **TypeScript**.
- **Automated Wallet Funding**
  - Integrated with **Flutterwave MFB** for instant one-time dynamic transfer accounts (**Wallet topup**) and dedicated permanent virtual accounts.
  - Uses a verified server-side webhook to confirm incoming bank transfers and credit user wallets automatically.
- **Complete Nigerian Provider Coverage**
  - Auto-detects the mobile network as a user types a phone number.
  - Displays official provider logos across selectors, cards, transaction history, and receipts:
    - **Mobile Networks:** MTN, Airtel, GLO, 9mobile
    - **Exam PINs:** WAEC, NECO, JAMB, NABTEB
    - **Electricity DisCos:** AEDC, BEDC, EEDC, EKEDC, IBEDC, IKEDC, JED, KAEDCO, KEDCO, PHED
- **Security Built In**
  - Authenticated user sessions, hashed NIN verification for permanent accounts, and a 4-digit transaction PIN required on purchases.
  - Sensitive keys and wallet operations stay strictly on the server — never exposed inside the app.
  - Graceful offline handling prevents failed requests and notifies users clearly when there is no internet connection.
- **User Account & Profile Management**
  - Profile photo upload, update, and removal directly inside the app.
  - Developer API key generation for authorized integrations.
  - Full account deletion control inside the app.
- **Automated Versioned Releases**
  - Automated build and release pipeline currently shipping **Dr Data v6.0.0** (`versionCode = 7`) for consistent, trackable updates.

---

## 4. 2-Minute Live Demo Script

1. **Open the app & sign in:** Show the clean interface, live wallet balance, and profile avatar.
2. **Show smart network detection:** Open Airtime or Data and start typing a Nigerian phone number — point out how the network logo switches automatically.
3. **Show wallet funding:** Open the funding screen and show how users can choose between a one-time transfer account or a permanent personal account.
4. **Show bill categories & logos:** Switch briefly through Education (Exam PINs) and Electricity DisCos so they see the full provider lineup.
5. **Show receipts & security:** Open a past transaction receipt and point out the transaction PIN protection in Security settings.

*Tip: Never show secret keys, backend dashboards, or live credentials while sharing your screen.*

---

## 5. Common Questions & Confident Answers

**Q: Is my money and data safe?**
> "Yes. Every wallet and purchase action goes through verified server-side checks, accounts require authenticated sign-in, and purchases are protected by your personal 4-digit transaction PIN. Sensitive keys are never stored inside the mobile app."

**Q: How fast does my wallet get funded after a bank transfer?**
> "Funding is automated. Once your transfer settles, the payment webhook verifies it and credits your wallet automatically."

**Q: Can it handle future updates and new providers?**
> "Yes. The app is built modularly with an automated release pipeline (currently on v6.0.0), so adding new plans, providers, or features is straightforward."

**Q: How do customers reach support?**
> "Support is built directly into the app via email (`support@drdata.ng`), phone (`07025070367`), and WhatsApp."
