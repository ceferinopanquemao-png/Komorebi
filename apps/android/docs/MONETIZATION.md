# Ad-free pricing: 300–500 CZK once

Recommendation: launch one free app with a **399 CZK one-time “Remove ads” purchase**, product ID `komorebi_remove_ads`. Retain all journaling, encryption, backup and synchronization features in the free app. One listing preserves reviews and installation history and avoids asking customers to migrate private journals between separately installed free/paid apps. A non-consumable purchase is restored with the same purchasing Google account; it is not a cross-platform desktop/Firefox entitlement and is not automatically family-shareable.

Configure the Czech consumer price in Play Console. Google sets or lets you adjust regional prices, taxes and rounding. The UI displays the price reported by Google Play Billing. Never charge in-app through a custom external card flow without separately evaluating applicable Play programs and regional rules. The default implementation uses Play Billing only.

Illustrative Czech economics assuming 21% VAT included and the standard **15% service fee if enrolled and eligible**:

| Consumer price | Excluding assumed VAT | After assumed 15% Play fee |
|---|---:|---:|
| 300 CZK | 247.93 CZK | 210.74 CZK |
| 399 CZK | 329.75 CZK | 280.29 CZK |
| 500 CZK | 413.22 CZK | 351.24 CZK |

Formula: price ÷ 1.21 × 0.85. These are estimates before income tax, refunds, exchange-rate effects, service hosting and support. At a 30% fee, corresponding estimates are 173.55, 230.83 and 289.26 CZK. Check your actual Console agreements, region, VAT treatment and fee program; 15% is not automatic for every developer or transaction. [Google's first-$1M fee announcement](https://android-developers.googleblog.com/2021/03/boosting-dev-success.html).

A small banner at this scale produces modest income. For example, **60 served impressions per monthly active user**, with a hypothetical **10–50 CZK eCPM**, yields about **0.60–3 CZK per user per month**. At 5–100 active users, that is roughly **3–300 CZK/month**, before consent refusal, no-fill and ad-free conversion. Visitors are not the same as active mobile users. These assumptions illustrate the arithmetic, not an AdMob forecast or guaranteed market rate.

At that example revenue, 399 CZK's estimated 280 CZK net equals roughly 93–467 months of that customer's banner revenue. Upfront purchase revenue is therefore attractive for a small private journal, but conversion may be low because 399 CZK is substantial simply to remove a small banner. Start at 399 CZK; compare conversion, refunds and reviews before choosing a 300 CZK introductory price or 499 CZK supporter price. Do not promise unlimited paid cloud storage: customers currently supply and pay for their own storage. A one-time payment funds no recurring storage allowance.

One-time customers expect indefinite ad-free access to the purchased app, not guaranteed lifetime product development. State that clearly in the listing without quietly expiring the entitlement. Test restores before promotion. Service operation and support still have continuing costs even with low user counts.
