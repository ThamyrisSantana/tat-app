# Screenshots

The images used by the main [README](../../README.md). They are not here yet.

## Why they are missing

The screenshots must show **demo mode only** (sample data, no login), so no real customer data or account details ever reach this public repository. They have not been captured yet because the development machine cannot run the Android emulator, so they have to be taken on a phone.

## Files to add

Portrait PNGs from a phone, without cropping, named exactly:

| File | Screen |
|---|---|
| `01-dashboard.png` | Início (dashboard with the violet hero card) |
| `02-customers.png` | Clientes (customer list) |
| `03-customer.png` | Cliente (customer page, Parcelas tab) |
| `04-new-sale.png` | Nova venda (with installments and the preview) |
| `05-purchase.png` | Compra (purchase with one bar per installment) |
| `06-payment.png` | Pagamento (payment sheet with the preview) |
| `07-receipt.png` | Comprovante (receipt) |
| `08-reports.png` | Relatórios (reports) |

## How to capture them

1. Build a debug APK **without** the Supabase lines in `android/local.properties` (comment out `supabase.url` and `supabase.anonKey`, build, then restore them). The app starts in demo mode with a banner at the top.
2. Install it on the phone, set the phone to Portuguese, and take the screenshots above. Check that the status bar shows no notifications or personal information.
3. Save the files here and uncomment the screenshot block in the main README.
