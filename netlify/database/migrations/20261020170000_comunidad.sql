-- Contadores de la comunidad de Códice y las invitaciones (créditos IA).
CREATE TABLE contadores (
  evento TEXT PRIMARY KEY,
  total BIGINT NOT NULL DEFAULT 0
);

INSERT INTO contadores (evento) VALUES
  ('visitas'), ('megusta'), ('compartidos'), ('descargas'), ('instalaciones');

-- Un código por persona que comparte. Un crédito IA por cada instalación hecha con su código.
CREATE TABLE referidos (
  codigo TEXT PRIMARY KEY,
  visitas BIGINT NOT NULL DEFAULT 0,
  descargas BIGINT NOT NULL DEFAULT 0,
  instalaciones BIGINT NOT NULL DEFAULT 0,
  creado TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
