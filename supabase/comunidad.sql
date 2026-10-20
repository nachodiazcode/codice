-- Contadores de la comunidad de Códice en Supabase.
-- Cópialo entero en Supabase → SQL Editor → «Run». Se puede correr más de una vez sin romper nada.
--
-- Las tablas quedan cerradas (RLS sin políticas): nadie las lee ni las escribe directamente.
-- Solo existen tres funciones públicas: sumar 1, leer los totales y leer lo de un código de invitación.
-- Así, aunque alguien vea la clave pública, lo único que puede hacer es lo mismo que hace la web.

create table if not exists public.contadores (
  evento text primary key,
  total bigint not null default 0
);

insert into public.contadores (evento) values
  ('visitas'), ('megusta'), ('compartidos'), ('descargas'), ('instalaciones')
on conflict (evento) do nothing;

create table if not exists public.referidos (
  codigo text primary key,
  visitas bigint not null default 0,
  descargas bigint not null default 0,
  instalaciones bigint not null default 0,
  creado timestamptz not null default now()
);

alter table public.contadores enable row level security;
alter table public.referidos enable row level security;

-- Los totales como un objeto: {"visitas": 12, "megusta": 3, ...}
create or replace function public.codice_totales()
returns jsonb
language sql
stable
security definer
set search_path = public
as $$
  select coalesce(jsonb_object_agg(evento, total), '{}'::jsonb) from public.contadores;
$$;

-- Suma 1 al evento y, si viene un código válido, también a quien invitó. Devuelve los totales.
create or replace function public.codice_sumar(p_evento text, p_ref text default '')
returns jsonb
language plpgsql
security definer
set search_path = public
as $$
begin
  if p_evento not in ('visitas', 'megusta', 'compartidos', 'descargas', 'instalaciones') then
    raise exception 'Evento desconocido: %', p_evento;
  end if;

  update public.contadores set total = total + 1 where evento = p_evento;

  if p_evento in ('visitas', 'descargas', 'instalaciones') and upper(coalesce(p_ref, '')) ~ '^[A-Z0-9]{6,12}$' then
    insert into public.referidos (codigo) values (upper(p_ref)) on conflict (codigo) do nothing;
    if p_evento = 'visitas' then
      update public.referidos set visitas = visitas + 1 where codigo = upper(p_ref);
    elsif p_evento = 'descargas' then
      update public.referidos set descargas = descargas + 1 where codigo = upper(p_ref);
    else
      update public.referidos set instalaciones = instalaciones + 1 where codigo = upper(p_ref);
    end if;
  end if;

  return public.codice_totales();
end;
$$;

-- Lo de un código de invitación: descargas, instalaciones y créditos (1 por instalación).
create or replace function public.codice_referido(p_codigo text)
returns jsonb
language sql
stable
security definer
set search_path = public
as $$
  select jsonb_build_object(
    'descargas', coalesce(max(descargas), 0),
    'instalaciones', coalesce(max(instalaciones), 0),
    'creditos', coalesce(max(instalaciones), 0))
  from public.referidos
  where codigo = upper(p_codigo);
$$;

-- Solo esas tres funciones quedan abiertas al público (rol anon).
revoke all on function public.codice_totales() from public;
revoke all on function public.codice_sumar(text, text) from public;
revoke all on function public.codice_referido(text) from public;
grant execute on function public.codice_totales() to anon, authenticated;
grant execute on function public.codice_sumar(text, text) to anon, authenticated;
grant execute on function public.codice_referido(text) to anon, authenticated;
