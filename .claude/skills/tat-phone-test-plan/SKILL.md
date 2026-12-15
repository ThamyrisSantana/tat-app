---
name: tat-phone-test-plan
description: Write the owner's phone test checklist (in pt-BR) for a TAT build - what to tap, what she should see, and how to report a problem - from the changes since her last tested build. Use when sending an APK, before a store release, or when the owner asks what to test.
---

# TAT phone test plan

The owner tests every build on her own phone (never an emulator). This skill turns the changes into a short checklist she can follow with one hand. Write it in **pt-BR**, in the app's own words (button names exactly as on screen).

## 1. Collect what to test

- Changes since her last tested build: `git log <last-tested-commit-or-tag>..HEAD --oneline`, the merged PRs and the version's `docs/releases/<versionName>.md`.
- Still unchecked items from `.claude/docs/testing.md` ("Not yet checked on a phone").
- Migrations the build needs (`.claude/docs/database.md`): if one is not confirmed as run, the first line of the plan is to run it in the Supabase SQL Editor.

## 2. Write the checklist

- Start with how to install: uninstall a build signed with a different key first if needed; Play Protect may need "Mais detalhes → Instalar mesmo assim".
- Group by screen, in the order she will walk through the app (Início, Clientes, Cliente, Nova venda, Compra, Pagamento, Comprovante, A receber, Relatórios, Produtos, Ajustes).
- Each item: one action and the expected result. Example: "Em uma compra sem pagamentos, toque em **Editar compra**, troque a quantidade e salve. As parcelas devem mudar de valor."
- Include the edges that matter: no internet (modo avião), a sale with payments, the last installment, a customer who owes nothing, going to another app and back, large font.
- Mark the risky items (money, deleting) with ⚠️ and suggest a test customer, never a real one.
- At most about 20 items; split into "essencial" and "se der tempo".

## 3. How to report

End with: "Se algo der errado, mande um print e diga em qual passo foi." Ask for the phone model and Android version once.

## 4. Deliver

Post the list in the thread (or a Claude Doc if it is long). When she reports back, move the checked items out of `.claude/docs/testing.md` with `tat-docs-sync`, and open fixes for what failed.
