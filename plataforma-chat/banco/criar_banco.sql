-- =====================================================================
-- Banco de dados da plataforma de bate-papo (Trabalho 1 - SD 2026)
-- Rode ESTE MESMO script nos dois servidores MySQL:
--   Banco A -> usado pelo Middleware A (principal)
--   Banco B -> usado pelo Middleware B (reserva, cópia independente)
--
--   mysql -u root -p < criar_banco.sql
--
-- Acesso remoto: no my.cnf (ou mysqld.cnf) do servidor deixe
--   bind-address = 0.0.0.0
-- e libere a porta 3306 no firewall.
-- =====================================================================

CREATE DATABASE IF NOT EXISTS chat CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE chat;

-- Usuários que já conversaram (dados recuperados após reiniciar os clientes)
CREATE TABLE IF NOT EXISTS usuarios (
    nickname       VARCHAR(40)  NOT NULL PRIMARY KEY,
    cor            VARCHAR(20)  NOT NULL,
    avatar         VARCHAR(60)  NOT NULL,
    plataforma     VARCHAR(10)  NOT NULL,          -- DESKTOP, WEB ou FLUTTER
    ultimo_acesso  DATETIME(3)  NOT NULL
);

-- Mensagens das conversas (substitui o antigo envios.txt).
-- id = UUID gerado pelo cliente: o mesmo id nunca é gravado duas vezes,
-- nem em reenvios nem na replicação entre os middlewares (INSERT IGNORE).
CREATE TABLE IF NOT EXISTS mensagens (
    id                 CHAR(36)     NOT NULL PRIMARY KEY,
    remetente          VARCHAR(40)  NOT NULL,
    destinatario       VARCHAR(40)  NOT NULL DEFAULT 'TODOS',
    plataforma         VARCHAR(10)  NOT NULL,      -- DESKTOP, WEB ou FLUTTER
    cor                VARCHAR(20)  NOT NULL,
    avatar             VARCHAR(60)  NOT NULL,
    modo               VARCHAR(10)  NOT NULL,      -- Fala, Grita, Xinga ou Gif
    conteudo           TEXT         NOT NULL,
    data_hora          DATETIME(3)  NOT NULL,
    middleware_origem  CHAR(1)      NOT NULL,      -- A ou B: quem recebeu do cliente
    replicada          BOOLEAN      NOT NULL DEFAULT FALSE, -- já entregue ao middleware parceiro?
    INDEX idx_data_hora (data_hora),
    INDEX idx_replicada (replicada)
);

-- Propagandas exibidas pelo serviço publicitário (arquivos na pasta publicidade/ do Tomcat)
CREATE TABLE IF NOT EXISTS propagandas (
    id         INT AUTO_INCREMENT PRIMARY KEY,
    arquivo    VARCHAR(100) NOT NULL UNIQUE,
    descricao  VARCHAR(200),
    ativa      BOOLEAN NOT NULL DEFAULT TRUE
);

INSERT IGNORE INTO propagandas(arquivo, descricao) VALUES
    ('propaganda1.gif', 'Café Mineiro - GIF animado'),
    ('propaganda2.png', 'UFCI - Engenharia de Computação'),
    ('propaganda3.gif', 'Pizzaria Distribuída - GIF animado'),
    ('propaganda4.png', 'Curso de Java RMI');

-- Usuário usado pelos middlewares para acessar o banco pela rede
CREATE USER IF NOT EXISTS 'chat'@'%' IDENTIFIED BY 'chat123';
GRANT SELECT, INSERT, UPDATE, DELETE ON chat.* TO 'chat'@'%';
FLUSH PRIVILEGES;
