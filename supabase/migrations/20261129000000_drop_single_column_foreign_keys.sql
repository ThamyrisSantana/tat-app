-- The per-seller migration added composite foreign keys (x_id, owner_id) but kept
-- the original single-column ones. With two relationships between the same tables
-- PostgREST cannot tell which one an embed such as
-- purchases?select=*,purchase_items(*) means and refuses it (PGRST201), so the app
-- could not download sales or payments.
--
-- The composite keys enforce everything the old ones did (owner_id is not null),
-- including on delete cascade, so the old ones are dropped.

alter table public.purchases drop constraint purchases_customer_id_fkey;
alter table public.purchase_items drop constraint purchase_items_purchase_id_fkey;
alter table public.purchase_items drop constraint purchase_items_product_id_fkey;
alter table public.installments drop constraint installments_purchase_id_fkey;
alter table public.payments drop constraint payments_customer_id_fkey;
alter table public.payment_allocations drop constraint payment_allocations_payment_id_fkey;
alter table public.payment_allocations drop constraint payment_allocations_installment_id_fkey;

-- PostgREST caches the schema: reload it so the embeds work right away.
notify pgrst, 'reload schema';
