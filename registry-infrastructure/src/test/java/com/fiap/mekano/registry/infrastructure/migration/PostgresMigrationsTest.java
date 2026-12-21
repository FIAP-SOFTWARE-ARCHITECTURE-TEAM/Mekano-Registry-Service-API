package com.fiap.mekano.registry.infrastructure.migration;

import com.fiap.mekano.registry.infrastructure.security.BcryptPasswordHasher;
import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationVersion;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Integracao das migrations Flyway contra PostgreSQL REAL (binario embarcado,
 * sem Docker). Os testes @QuarkusTest usam H2 sem Flyway e nao exercitam CHECKs,
 * indices parciais nem GRANTs; este teste cobre esse esquema de ponta a ponta:
 * RN-030-1, RN-061-1, RN-062-7, RN-063-6, RN-051-3 e RN-034.
 */
class PostgresMigrationsTest {

    private static final String SENHA_DEMO_ADMIN = "Mekano@Admin2026";
    private static final String CLIENTE_SEED = "11111111-1111-1111-1111-111111111111";

    private static EmbeddedPostgres postgres;
    private static DataSource dataSource;

    @BeforeAll
    static void iniciar() throws Exception {
        postgres = EmbeddedPostgres.builder().start();
        dataSource = postgres.getPostgresDatabase();
        flyway(dataSource, null).migrate();
    }

    @AfterAll
    static void parar() throws Exception {
        if (postgres != null) {
            postgres.close();
        }
    }

    private static Flyway flyway(DataSource ds, String alvo) {
        var config = Flyway.configure().dataSource(ds).locations("classpath:db/migration");
        if (alvo != null) {
            config.target(MigrationVersion.fromVersion(alvo));
        }
        return config.load();
    }

    // --- Esquema geral -----------------------------------------------------------------

    @Test
    void deveAplicarTodasAsMigrationsDoZeroAteAV11() {
        var info = flyway(dataSource, null).info();

        assertThat(info.current().getVersion().getVersion()).isEqualTo("11");
        assertThat(info.pending()).isEmpty();
    }

    // --- RN-030-1: so CPF, sem tipo de pessoa nem CNPJ ---------------------------------

    @Test
    void clientesNaoTemTipoPessoaNemCnpjNemIndiceDeCnpj() throws Exception {
        List<String> colunas = colunas("clientes");

        assertThat(colunas).doesNotContain("tipo_pessoa", "cnpj");
        assertThat(colunas).contains("cpf");
        assertThat(consultaUnica("select count(*) from pg_indexes where indexname = 'ux_clientes_cnpj_active'"))
                .isEqualTo("0");
        assertThat(consultaUnica("select is_nullable from information_schema.columns "
                + "where table_name = 'clientes' and column_name = 'cpf'")).isEqualTo("NO");
    }

    // --- RN-061-1: telefone obrigatorio, 10 ou 11 digitos ------------------------------

    @Test
    void telefoneEObrigatorioComCheckDeFormato() throws Exception {
        assertThat(consultaUnica("select is_nullable from information_schema.columns "
                + "where table_name = 'clientes' and column_name = 'telefone'")).isEqualTo("NO");
        assertThat(consultaUnica("select character_maximum_length from information_schema.columns "
                + "where table_name = 'clientes' and column_name = 'telefone'")).isEqualTo("11");
        assertThat(consultaUnica("select telefone from clientes where uuid = '" + CLIENTE_SEED + "'"))
                .isEqualTo("11999999999");

        for (String invalido : new String[]{"119999999", "119876543210", "5511987654321",
                "(11) 98765-4321", "11 98765 4321", "1198765432a"}) {
            assertThatThrownBy(() -> inserirCliente("cliente-" + UUID.randomUUID(), invalido))
                    .as("telefone %s deve violar o CHECK", invalido)
                    .isInstanceOf(SQLException.class)
                    .satisfies(e -> assertThat(sqlState(e)).isIn("23514", "22001"));
        }
        assertThatThrownBy(() -> inserirCliente(UUID.randomUUID().toString(), null))
                .isInstanceOf(SQLException.class)
                .satisfies(e -> assertThat(sqlState(e)).isEqualTo("23502"));

        inserirCliente("ok-" + UUID.randomUUID(), "1133334444");
        inserirCliente("ok-" + UUID.randomUUID(), "11987654321");
    }

    @Test
    void migrationV6NormalizaTelefonesLegadosENuncaDeixaNuloOuForaDoFormato() throws Exception {
        postgres.getPostgresDatabase().getConnection().createStatement().execute("create database legado");
        DataSource legado = postgres.getDatabase("postgres", "legado");
        flyway(legado, "5").migrate();

        try (Connection c = legado.getConnection(); Statement s = c.createStatement()) {
            s.execute(linhaLegada("00000000-0000-0000-0000-000000000001", "39053344705", "'(11) 98765-4321'"));
            s.execute(linhaLegada("00000000-0000-0000-0000-000000000002", "11144477735", "NULL"));
            s.execute(linhaLegada("00000000-0000-0000-0000-000000000003", "12345678909", "'+55 11 98765-4322'"));
            s.execute(linhaLegada("00000000-0000-0000-0000-000000000004", "00000000191", "'abc'"));
            s.execute(linhaLegada("00000000-0000-0000-0000-000000000005", "10000000005", "'(10) 98765-4321'"));
            s.execute(linhaLegada("00000000-0000-0000-0000-000000000006", "10000000006", "'2012345678'"));
        }

        flyway(legado, null).migrate();

        try (Connection c = legado.getConnection(); Statement s = c.createStatement()) {
            assertThat(telefoneDe(s, "00000000-0000-0000-0000-000000000001")).isEqualTo("11987654321");
            assertThat(telefoneDe(s, "00000000-0000-0000-0000-000000000002")).isEqualTo("11999990001");
            assertThat(telefoneDe(s, "00000000-0000-0000-0000-000000000003")).isEqualTo("11987654322");
            assertThat(telefoneDe(s, "00000000-0000-0000-0000-000000000004")).isEqualTo("11999990001");
            // DDD 10 nao existe: passaria no formato, mas o VO Telefone recusaria; vira o ficticio.
            assertThat(telefoneDe(s, "00000000-0000-0000-0000-000000000005")).isEqualTo("11999990001");
            // DDD 20 tambem nao existe (lista ANATEL).
            assertThat(telefoneDe(s, "00000000-0000-0000-0000-000000000006")).isEqualTo("11999990001");
            assertThat(telefoneDe(s, CLIENTE_SEED)).isEqualTo("11999999999");
        }
    }

    // --- RN-062-7: perfil do cliente so "cliente" ---------------------------------------

    @Test
    void perfilDoClienteEUnicoENaoEditavelNoBanco() throws Exception {
        assertThat(consultaUnica("select perfis from clientes where uuid = '" + CLIENTE_SEED + "'"))
                .isEqualTo("cliente");
        assertThat(consultaUnica("select column_default from information_schema.columns "
                + "where table_name = 'clientes' and column_name = 'perfis'")).contains("cliente");

        assertThatThrownBy(() -> executar("update clientes set perfis = 'administrador' where uuid = '" + CLIENTE_SEED + "'"))
                .isInstanceOf(SQLException.class)
                .satisfies(e -> assertThat(sqlState(e)).isEqualTo("23514"));
        assertThatThrownBy(() -> executar("update clientes set perfis = 'mecanico' where uuid = '" + CLIENTE_SEED + "'"))
                .isInstanceOf(SQLException.class);
        assertThatThrownBy(() -> executar(insertCliente("clientex", "'11987654321'", "'administrador'")))
                .isInstanceOf(SQLException.class)
                .satisfies(e -> assertThat(sqlState(e)).isEqualTo("23514"));
    }

    // --- RN-063-6: usuarios_equipe e seed do administrador ------------------------------

    @Test
    void usuariosEquipeTemPerfilRestritoEUsuarioUnicoEntreAtivos() throws Exception {
        assertThat(colunas("usuarios_equipe")).contains("senha_hash", "usuario", "perfil", "is_active")
                .doesNotContain("senha", "password");

        executar(insertUsuario("u-" + "joana", "joana", "mecanico", true));
        assertThatThrownBy(() -> executar(insertUsuario("u-" + "joana2", "joana", "recepcionista", true)))
                .isInstanceOf(SQLException.class)
                .satisfies(e -> assertThat(sqlState(e)).isEqualTo("23505"));

        // inativo libera o nome de usuario (unicidade so entre ativos)
        executar("update usuarios_equipe set is_active = false where usuario = 'joana'");
        executar(insertUsuario("u-" + "joana3", "joana", "almoxarife", true));

        for (String perfilInvalido : new String[]{"cliente", "ADMINISTRADOR", "financeiro", "service:os"}) {
            assertThatThrownBy(() -> executar(insertUsuario("p-" + perfilInvalido, "x" + perfilInvalido.hashCode(),
                    perfilInvalido, true)))
                    .isInstanceOf(SQLException.class)
                    .satisfies(e -> assertThat(sqlState(e)).isEqualTo("23514"));
        }
    }

    @Test
    void seedCriaOPrimeiroAdministradorAtivoComSenhaSoComoHash() throws Exception {
        try (Connection c = dataSource.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "select usuario, perfil, is_active, senha_hash from usuarios_equipe where usuario = 'admin'");
             ResultSet rs = ps.executeQuery()) {
            assertThat(rs.next()).isTrue();
            assertThat(rs.getString("perfil")).isEqualTo("administrador");
            assertThat(rs.getBoolean("is_active")).isTrue();
            String hash = rs.getString("senha_hash");
            assertThat(hash).startsWith("$2a$12$").doesNotContain(SENHA_DEMO_ADMIN);
            // a senha de demonstracao documentada confere com o hash gravado
            assertThat(new BcryptPasswordHasher().matches(SENHA_DEMO_ADMIN, hash)).isTrue();
            assertThat(new BcryptPasswordHasher().matches("outra-senha", hash)).isFalse();
            assertThat(rs.next()).isFalse();
        }
        // nenhuma coluna do banco guarda a senha em claro
        assertThat(consultaUnica("select count(*) from usuarios_equipe where senha_hash like '%" + SENHA_DEMO_ADMIN + "%'"))
                .isEqualTo("0");
    }

    // --- RN-034: auditoria da correcao de CPF --------------------------------------------

    @Test
    void tabelaDeCorrecoesDeDocumentoExisteComChaveParaCliente() throws Exception {
        assertThat(colunas("clientes_correcoes_documento"))
                .contains("cliente_uuid", "valor_anterior", "valor_novo", "corrigido_por", "corrigido_em")
                .doesNotContain("campo");
        assertThatThrownBy(() -> executar("insert into clientes_correcoes_documento "
                + "(cliente_uuid, valor_anterior, valor_novo, corrigido_por, corrigido_em) values "
                + "('99999999-9999-9999-9999-999999999999', '1', '2', 'admin', now())"))
                .isInstanceOf(SQLException.class)
                .satisfies(e -> assertThat(sqlState(e)).isEqualTo("23503"));
    }

    // --- RN-051-3: usuario somente leitura da funcao de login ------------------------------

    @Test
    void papelDeLeituraDoLoginNasceSemLoginSemSuperpoderesEESemSenhaNoRepositorio() throws Exception {
        assertThat(consultaUnica("select rolcanlogin::text from pg_roles where rolname = 'registry_login_ro'"))
                .isEqualTo("false");
        assertThat(consultaUnica("select rolsuper::text || rolcreaterole::text || rolcreatedb::text "
                + "from pg_roles where rolname = 'registry_login_ro'")).isEqualTo("falsefalsefalse");
        assertThat(consultaUnica("select (rolpassword is null)::text from pg_authid where rolname = 'registry_login_ro'"))
                .isEqualTo("true");
    }

    @Test
    void usuarioDeLeituraSoLeAsColunasDeLoginENaoEscreveEmNada() throws Exception {
        String senhaDeTeste = UUID.randomUUID().toString(); // gerada em memoria; nunca versionada
        executar("alter role registry_login_ro with login password '" + senhaDeTeste + "'");

        // sem "?user=postgres" na URL (ela prevaleceria sobre o usuario informado e mascararia o teste)
        String url = "jdbc:postgresql://localhost:" + postgres.getPort() + "/postgres";
        try (Connection c = DriverManager.getConnection(url, "registry_login_ro", senhaDeTeste);
             Statement s = c.createStatement()) {

            // leitura permitida: UUID, CPF, nome, status e perfil do cliente
            try (ResultSet rs = s.executeQuery(
                    "select uuid, cpf, nome, is_active, deleted_at, perfis from clientes where cpf = '52998224725'")) {
                assertThat(rs.next()).isTrue();
                assertThat(rs.getString("perfis")).isEqualTo("cliente");
            }
            // leitura permitida: colunas de login da equipe
            try (ResultSet rs = s.executeQuery(
                    "select uuid, usuario, nome, senha_hash, perfil, is_active, deleted_at from usuarios_equipe where usuario = 'admin'")) {
                assertThat(rs.next()).isTrue();
                assertThat(rs.getString("perfil")).isEqualTo("administrador");
            }

            // sem TELEFONE, EMAIL, endereco nem auditoria
            List<String> legiveis = new ArrayList<>();
            for (String coluna : new String[]{"telefone", "email", "endereco_logradouro", "created_by", "id"}) {
                try (ResultSet ignorado = s.executeQuery("select " + coluna + " from clientes")) {
                    legiveis.add(coluna);
                } catch (SQLException e) {
                    assertThat(sqlState(e)).as("coluna %s", coluna).isEqualTo("42501");
                }
            }
            assertThat(legiveis).as("colunas de clientes legiveis alem das de login").isEmpty();
            assertThatThrownBy(() -> s.executeQuery("select * from clientes")).isInstanceOf(SQLException.class)
                    .satisfies(e -> assertThat(sqlState(e)).isEqualTo("42501"));
            assertThatThrownBy(() -> s.executeQuery("select created_by from usuarios_equipe"))
                    .isInstanceOf(SQLException.class).satisfies(e -> assertThat(sqlState(e)).isEqualTo("42501"));

            // sem escrita
            assertThatThrownBy(() -> s.executeUpdate("update clientes set nome = 'x'")).isInstanceOf(SQLException.class);
            assertThatThrownBy(() -> s.executeUpdate("delete from clientes")).isInstanceOf(SQLException.class);
            assertThatThrownBy(() -> s.executeUpdate(insertCliente("hack", "'11987654321'", "'cliente'")))
                    .isInstanceOf(SQLException.class);
            assertThatThrownBy(() -> s.executeUpdate("update usuarios_equipe set perfil = 'administrador'"))
                    .isInstanceOf(SQLException.class);
            assertThatThrownBy(() -> s.executeUpdate("delete from usuarios_equipe")).isInstanceOf(SQLException.class);
            assertThatThrownBy(() -> s.executeUpdate("create table invasao (id int)")).isInstanceOf(SQLException.class);

            // sem acesso a nenhuma outra tabela
            for (String tabela : new String[]{"veiculos", "pecas", "servicos", "clientes_correcoes_documento",
                    "flyway_schema_history"}) {
                assertThatThrownBy(() -> s.executeQuery("select count(*) from " + tabela))
                        .as("tabela %s", tabela).isInstanceOf(SQLException.class)
                        .satisfies(e -> assertThat(sqlState(e)).isEqualTo("42501"));
            }
        } finally {
            executar("alter role registry_login_ro with nologin password null");
        }
    }

    // --- util ------------------------------------------------------------------------------------

    private static String insertCliente(String nome, String telefoneSql, String perfisSql) {
        String cpf = String.valueOf(System.nanoTime()).substring(0, 11);
        return "insert into clientes (uuid, nome, cpf, email, telefone, endereco_logradouro, endereco_cidade, "
                + "endereco_uf, endereco_cep, created_at, perfis) values ('" + UUID.randomUUID() + "', '" + nome
                + "', '" + cpf + "', 'a@b.com', " + telefoneSql + ", 'Rua', 'SP', 'SP', '01001000', now(), "
                + perfisSql + ")";
    }

    private static void inserirCliente(String nome, String telefone) throws SQLException {
        executar(insertCliente(nome, telefone == null ? "NULL" : "'" + telefone + "'", "'cliente'"));
    }

    private static String insertUsuario(String nome, String usuario, String perfil, boolean ativo) {
        return "insert into usuarios_equipe (uuid, usuario, nome, senha_hash, perfil, is_active, created_at) values ('"
                + UUID.randomUUID() + "', '" + usuario + "', '" + nome + "', '$2a$12$x', '" + perfil + "', "
                + ativo + ", now())";
    }

    private static String linhaLegada(String uuid, String cpf, String telefoneSql) {
        return "insert into clientes (uuid, nome, cpf, email, telefone, endereco_logradouro, endereco_cidade, "
                + "endereco_uf, endereco_cep, created_at) values ('" + uuid + "', 'Legado', '" + cpf
                + "', 'l@b.com', " + telefoneSql + ", 'Rua', 'SP', 'SP', '01001000', now())";
    }

    private static String sqlState(Throwable erro) {
        return ((SQLException) erro).getSQLState();
    }

    private static String telefoneDe(Statement s, String uuid) throws SQLException {
        try (ResultSet rs = s.executeQuery("select telefone from clientes where uuid = '" + uuid + "'")) {
            rs.next();
            return rs.getString(1);
        }
    }

    private static void executar(String sql) throws SQLException {
        try (Connection c = dataSource.getConnection(); Statement s = c.createStatement()) {
            s.execute(sql);
        }
    }

    private static String consultaUnica(String sql) throws SQLException {
        try (Connection c = dataSource.getConnection(); Statement s = c.createStatement();
             ResultSet rs = s.executeQuery(sql)) {
            rs.next();
            return rs.getString(1);
        }
    }

    private static List<String> colunas(String tabela) throws SQLException {
        List<String> colunas = new ArrayList<>();
        try (Connection c = dataSource.getConnection(); Statement s = c.createStatement();
             ResultSet rs = s.executeQuery("select column_name from information_schema.columns where table_name = '"
                     + tabela + "'")) {
            while (rs.next()) {
                colunas.add(rs.getString(1));
            }
        }
        return colunas;
    }
}
