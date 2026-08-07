-- ============================================================
--  Sistema Mec — Schema do banco SQL (MySQL / MariaDB)
--  Banco central compartilhado por Android, Web e App Local.
--  É executado automaticamente na 1ª inicialização do servidor.
-- ============================================================

CREATE TABLE IF NOT EXISTS usuario (
  id            INT AUTO_INCREMENT PRIMARY KEY,
  nome          VARCHAR(120) NOT NULL,
  email         VARCHAR(160) NOT NULL,
  senha_hash    VARCHAR(255) NOT NULL,
  criado_em     TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_usuario_email (email)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Tabela de sequências: guarda o "próximo código" global de cada entidade.
-- Usada para gerar códigos únicos que evitam colisão na sincronização offline.
CREATE TABLE IF NOT EXISTS sequencia (
  entidade      VARCHAR(40) PRIMARY KEY,
  proximo       BIGINT NOT NULL DEFAULT 1
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Catálogo de produtos/peças (para não digitar na mão em cada OS).
CREATE TABLE IF NOT EXISTS produto (
  id            INT AUTO_INCREMENT PRIMARY KEY,
  codigo        BIGINT NULL,
  nome          VARCHAR(160) NOT NULL,
  valor         DECIMAL(10,2) NOT NULL DEFAULT 0,
  unidade       VARCHAR(20)  NOT NULL DEFAULT 'un',
  criado_em     TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  atualizado_em TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uk_produto_codigo (codigo)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Catálogo de serviços (mão de obra) com valor padrão.
CREATE TABLE IF NOT EXISTS servico_catalogo (
  id            INT AUTO_INCREMENT PRIMARY KEY,
  codigo        BIGINT NULL,
  nome          VARCHAR(160) NOT NULL,
  valor         DECIMAL(10,2) NOT NULL DEFAULT 0,
  criado_em     TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  atualizado_em TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uk_servcat_codigo (codigo)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS cliente (
  id            INT AUTO_INCREMENT PRIMARY KEY,
  codigo        BIGINT NULL,
  nome          VARCHAR(160) NOT NULL,
  telefone      VARCHAR(40)  NOT NULL DEFAULT '',
  email         VARCHAR(160) NOT NULL DEFAULT '',
  observacao    TEXT,
  criado_em     TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  atualizado_em TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uk_cliente_codigo (codigo)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS veiculo (
  id            INT AUTO_INCREMENT PRIMARY KEY,
  codigo        BIGINT NULL,
  cliente_id    INT NOT NULL,
  marca         VARCHAR(80)  NOT NULL DEFAULT '',
  modelo        VARCHAR(120) NOT NULL DEFAULT '',
  placa         VARCHAR(16)  NOT NULL DEFAULT '',
  ano           VARCHAR(10)  NOT NULL DEFAULT '',
  cor           VARCHAR(40)  NOT NULL DEFAULT '',
  criado_em     TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  atualizado_em TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  KEY idx_veiculo_cliente (cliente_id),
  UNIQUE KEY uk_veiculo_codigo (codigo),
  CONSTRAINT fk_veiculo_cliente FOREIGN KEY (cliente_id)
    REFERENCES cliente(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS ordem_servico (
  id                INT AUTO_INCREMENT PRIMARY KEY,
  codigo            BIGINT NULL,
  cliente_id        INT NOT NULL,
  veiculo_id        INT NOT NULL,
  data              VARCHAR(30) NOT NULL DEFAULT '',
  status            VARCHAR(40) NOT NULL DEFAULT 'ABERTA',
  descricao         TEXT,
  valor_total       DECIMAL(12,2) NOT NULL DEFAULT 0,
  pago              TINYINT(1) NOT NULL DEFAULT 0,
  -- Fluxo de aprovação pelo cliente
  aprovacao_token   VARCHAR(64) NULL,
  aprovacao_status  VARCHAR(20) NOT NULL DEFAULT 'NAO_ENVIADO', -- NAO_ENVIADO | PENDENTE | APROVADA | REPROVADA
  aprovacao_data    VARCHAR(30) NULL,
  aprovacao_obs     TEXT,
  criado_em         TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  atualizado_em     TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  KEY idx_os_cliente (cliente_id),
  KEY idx_os_veiculo (veiculo_id),
  UNIQUE KEY uk_os_codigo (codigo),
  UNIQUE KEY uk_os_aprov_token (aprovacao_token),
  CONSTRAINT fk_os_cliente FOREIGN KEY (cliente_id)
    REFERENCES cliente(id) ON DELETE CASCADE,
  CONSTRAINT fk_os_veiculo FOREIGN KEY (veiculo_id)
    REFERENCES veiculo(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS servico (
  id            INT AUTO_INCREMENT PRIMARY KEY,
  os_id         INT NOT NULL,
  descricao     VARCHAR(255) NOT NULL DEFAULT '',
  valor         DECIMAL(12,2) NOT NULL DEFAULT 0,
  -- Aprovação item a item pelo cliente (1 = mantém no serviço, 0 = cliente removeu)
  aprovado      TINYINT(1) NOT NULL DEFAULT 1,
  KEY idx_servico_os (os_id),
  CONSTRAINT fk_servico_os FOREIGN KEY (os_id)
    REFERENCES ordem_servico(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS peca (
  id            INT AUTO_INCREMENT PRIMARY KEY,
  os_id         INT NOT NULL,
  descricao     VARCHAR(255) NOT NULL DEFAULT '',
  quantidade    DECIMAL(12,2) NOT NULL DEFAULT 1,
  valor         DECIMAL(12,2) NOT NULL DEFAULT 0,
  -- Aprovação item a item pelo cliente (1 = mantém, 0 = cliente removeu)
  aprovado      TINYINT(1) NOT NULL DEFAULT 1,
  KEY idx_peca_os (os_id),
  CONSTRAINT fk_peca_os FOREIGN KEY (os_id)
    REFERENCES ordem_servico(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ============================================================
--  CHECKLIST / VISTORIA (entrada e saída do veículo)
-- ============================================================
CREATE TABLE IF NOT EXISTS vistoria (
  id                INT AUTO_INCREMENT PRIMARY KEY,
  os_id             INT NOT NULL,
  veiculo_id        INT NOT NULL,
  tipo              VARCHAR(10) NOT NULL DEFAULT 'ENTRADA', -- ENTRADA | SAIDA
  data              VARCHAR(30) NOT NULL DEFAULT '',
  quilometragem     VARCHAR(20) NOT NULL DEFAULT '',
  nivel_combustivel VARCHAR(20) NOT NULL DEFAULT '', -- VAZIO | 1/4 | 1/2 | 3/4 | CHEIO
  observacoes       TEXT,
  responsavel       VARCHAR(120) NOT NULL DEFAULT '',
  -- Checklist por link enviado ao mecânico
  token             VARCHAR(64) NULL,
  status            VARCHAR(20) NOT NULL DEFAULT 'PENDENTE', -- PENDENTE | CONCLUIDA
  criado_em         TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_vistoria_os (os_id),
  KEY idx_vistoria_veiculo (veiculo_id),
  UNIQUE KEY uk_vistoria_token (token),
  CONSTRAINT fk_vistoria_os FOREIGN KEY (os_id)
    REFERENCES ordem_servico(id) ON DELETE CASCADE,
  CONSTRAINT fk_vistoria_veiculo FOREIGN KEY (veiculo_id)
    REFERENCES veiculo(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS vistoria_item (
  id            INT AUTO_INCREMENT PRIMARY KEY,
  vistoria_id   INT NOT NULL,
  item          VARCHAR(120) NOT NULL,
  estado        VARCHAR(20) NOT NULL DEFAULT 'OK', -- OK | AVARIA | NAO_APLICA
  observacao    VARCHAR(255) NOT NULL DEFAULT '',
  KEY idx_vistoria_item (vistoria_id),
  CONSTRAINT fk_item_vistoria FOREIGN KEY (vistoria_id)
    REFERENCES vistoria(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Fotos anexadas ao checklist (tiradas pelo mecânico via link)
CREATE TABLE IF NOT EXISTS vistoria_foto (
  id            INT AUTO_INCREMENT PRIMARY KEY,
  vistoria_id   INT NOT NULL,
  arquivo       VARCHAR(255) NOT NULL,
  legenda       VARCHAR(255) NOT NULL DEFAULT '',
  criado_em     VARCHAR(30) NOT NULL DEFAULT '',
  KEY idx_foto_vistoria (vistoria_id),
  CONSTRAINT fk_foto_vistoria FOREIGN KEY (vistoria_id)
    REFERENCES vistoria(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
