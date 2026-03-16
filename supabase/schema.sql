begin;

create table if not exists public.projects (
  user_id uuid not null references auth.users(id) on delete cascade,
  id bigint not null,
  title text not null default '',
  due_date text not null default '',
  priority text not null default 'NONE'
    check (priority in ('HIGH', 'MEDIUM', 'LOW', 'NONE')),
  tags text not null default '[]',
  objective_amount text not null default '',
  objective_unit text not null default '',
  objective_notes text not null default '',
  progress double precision not null default 0.0,
  created_at bigint not null default (extract(epoch from now()) * 1000)::bigint,
  primary key (user_id, id)
);

create table if not exists public.tasks (
  user_id uuid not null references auth.users(id) on delete cascade,
  id bigint not null,
  title text not null default '',
  due_date text not null default '',
  due_time text not null default '',
  priority text not null default 'NONE'
    check (priority in ('HIGH', 'MEDIUM', 'LOW', 'NONE')),
  tags text not null default '[]',
  completed boolean not null default false,
  completed_date text,
  time_allocated integer,
  objective_amount text not null default '',
  objective_unit text not null default '',
  objective_notes text not null default '',
  project_id bigint,
  recurrence_type text not null default 'NONE'
    check (recurrence_type in ('NONE', 'DAILY', 'WEEKLY', 'MONTHLY', 'CUSTOM')),
  recurrence_interval integer,
  recurrence_unit text
    check (recurrence_unit is null or recurrence_unit in ('DAY', 'WEEK', 'MONTH')),
  recurrence_days_of_week text not null default '[]',
  in_today boolean not null default false,
  created_at bigint not null default (extract(epoch from now()) * 1000)::bigint,
  primary key (user_id, id),
  constraint tasks_project_fk
    foreign key (user_id, project_id)
    references public.projects(user_id, id)
    on delete set null
);

create table if not exists public.conversations (
  user_id uuid not null references auth.users(id) on delete cascade,
  id text not null,
  title text not null default 'New Conversation',
  messages text not null default '[]',
  created_at bigint not null default (extract(epoch from now()) * 1000)::bigint,
  primary key (user_id, id)
);

create index if not exists idx_projects_user_created_at on public.projects (user_id, created_at);

create index if not exists idx_tasks_user_project_id on public.tasks (user_id, project_id);
create index if not exists idx_tasks_user_due_date on public.tasks (user_id, due_date);
create index if not exists idx_tasks_user_in_today on public.tasks (user_id, in_today);
create index if not exists idx_tasks_user_completed_due on public.tasks (user_id, completed, due_date);
create index if not exists idx_conversations_user_created_at on public.conversations (user_id, created_at);

alter table public.projects enable row level security;
alter table public.tasks enable row level security;
alter table public.conversations enable row level security;

drop policy if exists projects_select_own on public.projects;
create policy projects_select_own
  on public.projects
  for select
  to authenticated
  using (auth.uid() = user_id);

drop policy if exists projects_insert_own on public.projects;
create policy projects_insert_own
  on public.projects
  for insert
  to authenticated
  with check (auth.uid() = user_id);

drop policy if exists projects_update_own on public.projects;
create policy projects_update_own
  on public.projects
  for update
  to authenticated
  using (auth.uid() = user_id)
  with check (auth.uid() = user_id);

drop policy if exists projects_delete_own on public.projects;
create policy projects_delete_own
  on public.projects
  for delete
  to authenticated
  using (auth.uid() = user_id);

drop policy if exists tasks_select_own on public.tasks;
create policy tasks_select_own
  on public.tasks
  for select
  to authenticated
  using (auth.uid() = user_id);

drop policy if exists tasks_insert_own on public.tasks;
create policy tasks_insert_own
  on public.tasks
  for insert
  to authenticated
  with check (auth.uid() = user_id);

drop policy if exists tasks_update_own on public.tasks;
create policy tasks_update_own
  on public.tasks
  for update
  to authenticated
  using (auth.uid() = user_id)
  with check (auth.uid() = user_id);

drop policy if exists tasks_delete_own on public.tasks;
create policy tasks_delete_own
  on public.tasks
  for delete
  to authenticated
  using (auth.uid() = user_id);

drop policy if exists conversations_select_own on public.conversations;
create policy conversations_select_own
  on public.conversations
  for select
  to authenticated
  using (auth.uid() = user_id);

drop policy if exists conversations_insert_own on public.conversations;
create policy conversations_insert_own
  on public.conversations
  for insert
  to authenticated
  with check (auth.uid() = user_id);

drop policy if exists conversations_update_own on public.conversations;
create policy conversations_update_own
  on public.conversations
  for update
  to authenticated
  using (auth.uid() = user_id)
  with check (auth.uid() = user_id);

drop policy if exists conversations_delete_own on public.conversations;
create policy conversations_delete_own
  on public.conversations
  for delete
  to authenticated
  using (auth.uid() = user_id);

commit;