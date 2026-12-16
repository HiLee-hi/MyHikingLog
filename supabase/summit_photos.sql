-- step 7: summit photos. run once (new projects too: storage bucket + policies)

-- ordered photo ids, first = cover. file: summit-photos/<user_id>/<photo_id>.jpg
alter table summit_records
  add column if not exists photo_ids text[] not null default '{}' check (cardinality(photo_ids) <= 5);

-- private bucket, jpeg only, resized in the app (long side 1600px)
insert into storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
values ('summit-photos', 'summit-photos', false, 5242880, array['image/jpeg']);

-- own folder only: first path segment = user id
create policy "Users can read their own summit photos"
  on storage.objects for select to authenticated
  using (bucket_id = 'summit-photos' and (storage.foldername(name))[1] = (select auth.uid())::text);

create policy "Users can upload their own summit photos"
  on storage.objects for insert to authenticated
  with check (bucket_id = 'summit-photos' and (storage.foldername(name))[1] = (select auth.uid())::text);

-- upsert = true re-uploads need update too
create policy "Users can replace their own summit photos"
  on storage.objects for update to authenticated
  using (bucket_id = 'summit-photos' and (storage.foldername(name))[1] = (select auth.uid())::text);

create policy "Users can delete their own summit photos"
  on storage.objects for delete to authenticated
  using (bucket_id = 'summit-photos' and (storage.foldername(name))[1] = (select auth.uid())::text);
