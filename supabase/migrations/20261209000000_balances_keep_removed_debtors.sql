-- A removed customer who still owes stays in customer_balances until paid
-- off, marked by the new column `removed`. Before, removing a customer with an
-- open installment hid the debt from the customers list and the overdue list,
-- while the home screen and "A receber" (which read the installments) still
-- showed it. The app mirrors this in SalesSnapshot.customerBalances.
--
-- New sales for a removed customer are still refused (create_purchase and
-- update_purchase look for deleted_at is null); payments are still accepted.

create or replace view public.customer_balances
with (security_invoker = true) as
select
  c.id as customer_id,
  c.name,
  c.phone,
  coalesce(sum(i.amount - i.paid_amount), 0)::numeric(10, 2) as open_amount,
  coalesce(sum(i.amount - i.paid_amount) filter (
    where i.due_date < public.local_today()
  ), 0)::numeric(10, 2) as overdue_amount,
  min(i.due_date) as next_due_date,
  c.deleted_at is not null as removed
from public.customers c
left join public.purchases p
  on p.customer_id = c.id and p.canceled_at is null
left join public.installments i
  on i.purchase_id = p.id and i.paid_amount < i.amount
group by c.id, c.name, c.phone, c.deleted_at
having c.deleted_at is null or coalesce(sum(i.amount - i.paid_amount), 0) > 0;
