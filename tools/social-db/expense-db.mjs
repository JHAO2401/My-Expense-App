import {readFile} from 'node:fs/promises';

// Tests use the same current installation that is pasted into Supabase SQL Editor.
export const expenseDb = (await readFile(new URL('../../supabase/expense_db.sql', import.meta.url), 'utf8'))
    .replaceAll('\r\n', '\n');

export function tableDefinition(name) {
    const match = expenseDb.match(new RegExp('create table if not exists public\\.' + name + ' \\([\\s\\S]*?\\n\\);'));
    if (!match) throw new Error('Missing table ' + name);
    return match[0];
}

export function functionDefinitions(excluded = [], included = null) {
    const matches = [...expenseDb.matchAll(/create or replace function public\.([^(]+)\([\s\S]*?\$fn\$;/g)]
        .filter(match => !excluded.includes(match[1]) && (!included || included.includes(match[1])));
    const names = new Set(matches.map(match => match[1]));
    const permissions = [...expenseDb.matchAll(/(?:revoke all|grant execute) on function public\.([^(]+)[^;]*;/g)]
        .filter(match => names.has(match[1])).map(match => match[0]);
    return "set check_function_bodies = off;\n" + matches.map(match => match[0]).join('\n\n') +
        "\nset check_function_bodies = on;\n" + permissions.join('\n');
}

export function triggerDefinition(name) {
    const match = expenseDb.match(new RegExp('CREATE TRIGGER ' + name + ' [^;]+;'));
    if (!match) throw new Error('Missing trigger ' + name);
    return match[0];
}

export async function installTestDatabase(db) {
    await db.exec(`
 create role authenticated;create role anon;create role service_role bypassrls;
 create schema auth;create schema storage;create schema realtime;
 create table auth.users(id uuid primary key,email text,raw_user_meta_data jsonb default '{}');
 create function auth.uid() returns uuid language sql stable as $$select nullif(current_setting('request.jwt.claim.sub',true),'')::uuid$$;
 create table storage.buckets(id text primary key,name text,public boolean,file_size_limit bigint,allowed_mime_types text[]);
 create table storage.objects(id uuid primary key default gen_random_uuid(),bucket_id text references storage.buckets,name text,owner_id text,unique(bucket_id,name));
 create table realtime.messages(id bigint generated always as identity primary key,extension text,payload jsonb);
 create function realtime.topic() returns text language sql stable as $$select current_setting('realtime.topic',true)$$;
 grant usage on schema public,auth,storage,realtime to authenticated,anon;
 grant select,insert,update,delete on storage.objects,realtime.messages to authenticated;
 grant usage,select on all sequences in schema realtime to authenticated;
 alter table storage.objects enable row level security;
 alter table realtime.messages enable row level security;
 `);
    await db.exec(expenseDb);
}

export async function seedUsers(db, names) {
    for (const [index, name] of names.entries()) {
        const id = index + 1;
        const uid = '00000000-0000-0000-0000-' + String(id).padStart(12, '0');
        await db.query('insert into auth.users(id,email,raw_user_meta_data) values($1,$2,$3)',
            [uid, id + '@test.invalid', JSON.stringify({name: name ?? ''})]);
    }
}
