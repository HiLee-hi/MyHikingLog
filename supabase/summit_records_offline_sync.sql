-- step 7-0: offline save. run once on a project made with the old summit_records.sql

-- drop the old trigger first, else the backfill below bumps updated_at
drop trigger summit_records_updated_at on summit_records;
drop function set_updated_at();

alter table summit_records add column edited_at timestamptz not null default now();
update summit_records set edited_at = updated_at;

-- pull cursor
create index summit_records_user_updated_at on summit_records (user_id, updated_at);

-- older edit than the stored one (offline device) -> keep the stored row
create or replace function summit_records_before_update() returns trigger
language plpgsql
set search_path = ''
as $$
begin
  if new.edited_at < old.edited_at then
    return old;
  end if;
  new.updated_at = now();
  return new;
end;
$$;

create trigger summit_records_before_update
  before update on summit_records
  for each row execute function summit_records_before_update();
