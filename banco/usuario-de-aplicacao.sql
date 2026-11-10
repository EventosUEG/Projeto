-- =====================================================================
-- Usuário de aplicação — rode UMA vez, como administrador do MariaDB:
--     mysql -u root -p < banco/usuario-de-aplicacao.sql
--
-- Por que a aplicação não usa `root`:
--
--   1. Prática. Uma aplicação não deve conectar como superusuário do banco. Um
--      defeito de SQL que hoje afetaria uma tabela, como root afetaria o servidor.
--      Os GRANT abaixo limitam o estrago aos dois bancos do projeto.
--
--   2. Concreta. Em instalação padrão no Windows, o `root` do MariaDB costuma
--      aceitar apenas conexão local pelo socket/named pipe. O driver JDBC conecta
--      por TCP, e a negociação termina em "GSS-API authentication exception" — o
--      login funciona no cliente `mysql` e falha na aplicação, o que é um jeito
--      especialmente confuso de quebrar.
--
-- A senha abaixo é de DESENVOLVIMENTO e está versionada de propósito, para que
-- qualquer integrante suba o ambiente seguindo só o README. Ela não protege nada
-- além de um banco local com dados de demonstração inventados. Numa implantação
-- real, troque-a e mantenha-a fora do repositório.
-- =====================================================================

CREATE USER IF NOT EXISTS 'eventos'@'localhost' IDENTIFIED BY 'eventos';
CREATE USER IF NOT EXISTS 'eventos'@'127.0.0.1' IDENTIFIED BY 'eventos';

CREATE DATABASE IF NOT EXISTS plataforma_eventos
    CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

-- Banco separado para os testes de persistência: eles apagam todas as tabelas
-- entre casos, e apontá-los para o banco de demonstração destruiria a carga.
CREATE DATABASE IF NOT EXISTS plataforma_eventos_teste
    CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

GRANT ALL PRIVILEGES ON plataforma_eventos.*       TO 'eventos'@'localhost';
GRANT ALL PRIVILEGES ON plataforma_eventos.*       TO 'eventos'@'127.0.0.1';
GRANT ALL PRIVILEGES ON plataforma_eventos_teste.* TO 'eventos'@'localhost';
GRANT ALL PRIVILEGES ON plataforma_eventos_teste.* TO 'eventos'@'127.0.0.1';

FLUSH PRIVILEGES;
