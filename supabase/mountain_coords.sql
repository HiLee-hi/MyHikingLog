-- step 5: geocoded coords for mountains outside the top 100. run once in Supabase SQL Editor
-- written only by the geocode edge function (service role), app doesn't read it

create table mountain_coords (
  -- "forest-<mntilistno>"
  mountain_id text primary key,
  -- address that was geocoded. changed address -> geocode again
  address text not null,
  -- null = Naver found nothing for this address
  latitude double precision,
  longitude double precision,
  updated_at timestamptz not null default now()
);

-- RLS on, no policies -> only service role
alter table mountain_coords enable row level security;
