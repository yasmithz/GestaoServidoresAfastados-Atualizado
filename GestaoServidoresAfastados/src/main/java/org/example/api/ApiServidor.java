
package org.example.api;

import com.google.gson.*;
import com.sun.net.httpserver.*;

import br.edu.ifpa.gestaoescola.database.ConexaoMySQL;

import java.io.*;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.sql.*;
import java.util.*;

public class ApiServidor {

    private static final Gson gson = new GsonBuilder().serializeNulls().create();

    public static void main(String[] args) throws IOException { org.example.ServidorWeb.main(args); }

    public static void processar(HttpExchange ex) throws IOException {

        if (!org.example.Seguranca.autorizar(ex)) return;
        String[] partes = ex.getRequestURI().getPath()
                .replace("/api/", "").split("/");

        String entidade = partes.length==0 ? "" : partes[0];
        String metodo = ex.getRequestMethod();

        try {
            Long id = partes.length > 1 ? Long.parseLong(partes[1]) : null;
            if(partes.length>2 || (id!=null && id<=0)) throw new IllegalArgumentException();
            Object resultado;

            if (metodo.equals("GET")) {
                resultado = listar(entidade);

            } else if (metodo.equals("POST")) {
                JsonObject dados = lerJson(ex);
                cadastrar(entidade, dados);
                resultado = Map.of("mensagem", "Cadastro realizado!");

            } else if (metodo.equals("PUT") && id != null) {
                JsonObject dados = lerJson(ex);
                atualizar(entidade, id, dados);
                resultado = Map.of("mensagem", "Atualização realizada!");

            } else if (metodo.equals("DELETE") && id != null) {
                excluir(entidade, id);
                resultado = Map.of("mensagem", "Exclusão realizada!");

            } else {
                responder(ex, 405, "{\"erro\":\"Método inválido\"}",
                        "application/json");
                return;
            }

            responder(ex, 200, gson.toJson(resultado),
                    "application/json; charset=UTF-8");

        } catch (Exception e) {
            e.printStackTrace();

            responder(ex, 400,
                    gson.toJson(Map.of("erro",
                            (e instanceof SQLException ? "Operação recusada. Confira campos obrigatórios, duplicidades, datas e vínculos com outros registros." : "Dados inválidos. Confira os campos."))),
                    "application/json; charset=UTF-8");
        }
    }

    private static List<Map<String, Object>> listar(String entidade)
            throws SQLException {

        String sql = switch (entidade) {
            case "servidores" -> """
                SELECT id_servidor AS id, nome, matricula, cpf,
                       departamento, cargo
                FROM servidor ORDER BY nome
                """;

            case "afastamentos" -> """
                SELECT id_afastamento AS id, id_servidor AS servidorId,
                       tipo_afastamento AS tipo,
                       data_inicio AS dataInicio,
                       data_fim_prevista AS dataFimPrevista,
                       data_fim_efetiva AS dataFimEfetiva,
                       status, observacoes
                FROM afastamento ORDER BY data_inicio
                """;

            case "relatorios" -> """
                SELECT id_relatorio AS id,
                       id_afastamento AS afastamentoId,
                       arquivo_relatorio AS arquivoRelatorio,
                       status_entrega AS statusEntrega,
                       ano_referencia AS anoReferencia,
                       semestre,
                       data_limite_submissao AS dataLimiteSubmissao,
                       data_entrega AS dataEntrega
                FROM relatorio_semestral ORDER BY ano_referencia, semestre
                """;

            case "pendencias" -> """
                SELECT p.id_pendencia AS id,
                       id_afastamento AS afastamentoId,
                       pr.id_relatorio AS relatorioId,
                       descricao, data_abertura AS dataAbertura,
                       data_resolucao AS dataResolucao,
                       status_pendencia AS statusPendencia
                FROM pendencia p LEFT JOIN pendencia_relatorio pr ON pr.id_pendencia=p.id_pendencia ORDER BY data_abertura
                """;

            case "alertas" -> """
                SELECT id_alerta AS id,
                       id_pendencia AS pendenciaId,
                       mensagem_alerta AS mensagemAlerta,
                       dias_antecedencia AS diasAntecedencia,
                       status_envio AS statusEnvio,
                       data_envio AS dataEnvio
                FROM alerta_prazo ORDER BY id_alerta
                """;

            default -> throw new IllegalArgumentException(
                    "Entidade desconhecida: " + entidade);
        };

        List<Map<String, Object>> lista = new ArrayList<>();

        try (Connection c = ConexaoMySQL.conectar();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            ResultSetMetaData meta = rs.getMetaData();

            while (rs.next()) {
                Map<String, Object> linha = new LinkedHashMap<>();

                for (int i = 1; i <= meta.getColumnCount(); i++) {
                    Object valor = rs.getObject(i);

                    if (valor instanceof java.time.temporal.TemporalAccessor || valor instanceof java.util.Date) {
                        valor = valor.toString();
                    } else if (valor instanceof Timestamp) {
                        valor = valor.toString();
                    }

                    linha.put(meta.getColumnLabel(i), valor);
                }

                lista.add(linha);
            }
        }

        return lista;
    }

    private static void cadastrar(String entidade, JsonObject d)
            throws SQLException {

        if(entidade.equals("pendencias")) { persistirPendencia(d,null); return; }
        String sql = switch (entidade) {
            case "servidores" ->
                    "INSERT INTO servidor (nome, matricula, cpf, departamento, cargo) VALUES (?, ?, ?, ?, ?)";

            case "afastamentos" ->
                    "INSERT INTO afastamento (id_servidor, tipo_afastamento, data_inicio, data_fim_prevista, data_fim_efetiva, status, observacoes) VALUES (?, ?, ?, ?, ?, ?, ?)";

            case "relatorios" ->
                    "INSERT INTO relatorio_semestral (id_afastamento, arquivo_relatorio, status_entrega, ano_referencia, semestre, data_limite_submissao, data_entrega) VALUES (?, ?, ?, ?, ?, ?, ?)";


            case "alertas" ->
                    "INSERT INTO alerta_prazo (id_pendencia, mensagem_alerta, dias_antecedencia, status_envio, data_envio) VALUES (?, ?, ?, ?, ?)";

            default -> throw new IllegalArgumentException("Entidade inválida");
        };

        try (Connection c = ConexaoMySQL.conectar();
             PreparedStatement ps = c.prepareStatement(sql)) {

            preencher(entidade, d, ps);
            if(ps.executeUpdate()!=1) throw new SQLException("Registro não encontrado.");
        }
    }

    private static void atualizar(String entidade, long id, JsonObject d)
            throws SQLException {

        if(entidade.equals("pendencias")) { persistirPendencia(d,id); return; }
        String sql = switch (entidade) {
            case "servidores" ->
                    "UPDATE servidor SET nome=?, matricula=?, cpf=?, departamento=?, cargo=? WHERE id_servidor=?";

            case "afastamentos" ->
                    "UPDATE afastamento SET id_servidor=?, tipo_afastamento=?, data_inicio=?, data_fim_prevista=?, data_fim_efetiva=?, status=?, observacoes=? WHERE id_afastamento=?";

            case "relatorios" ->
                    "UPDATE relatorio_semestral SET id_afastamento=?, arquivo_relatorio=?, status_entrega=?, ano_referencia=?, semestre=?, data_limite_submissao=?, data_entrega=? WHERE id_relatorio=?";


            case "alertas" ->
                    "UPDATE alerta_prazo SET id_pendencia=?, mensagem_alerta=?, dias_antecedencia=?, status_envio=?, data_envio=? WHERE id_alerta=?";

            default -> throw new IllegalArgumentException("Entidade inválida");
        };

        try (Connection c = ConexaoMySQL.conectar();
             PreparedStatement ps = c.prepareStatement(sql)) {

            preencher(entidade, d, ps);
            ps.setLong(quantidadeCampos(entidade) + 1, id);
            if(ps.executeUpdate()!=1) throw new SQLException("Registro não encontrado.");
        }
    }

    private static int quantidadeCampos(String entidade) {
        return switch (entidade) {
            case "servidores" -> 5;
            case "afastamentos" -> 7;
            case "relatorios" -> 7;

            case "alertas" -> 5;
            default -> throw new IllegalArgumentException("Entidade inválida");
        };
    }

    private static void preencher(
            String entidade, JsonObject d, PreparedStatement ps)
            throws SQLException {

        validar(entidade,d);
        switch (entidade) {

            case "servidores" -> {
                ps.setString(1, texto(d, "nome"));
                ps.setString(2, texto(d, "matricula"));
                ps.setString(3, texto(d, "cpf"));
                ps.setString(4, texto(d, "departamento"));
                ps.setString(5, texto(d, "cargo"));
            }

            case "afastamentos" -> {
                ps.setLong(1, numero(d, "servidorId"));
                ps.setString(2, texto(d, "tipo"));
                ps.setDate(3, data(d, "dataInicio"));
                ps.setDate(4, data(d, "dataFimPrevista"));
                ps.setDate(5, data(d, "dataFimEfetiva"));
                ps.setString(6, texto(d, "status"));
                ps.setString(7, texto(d, "observacoes"));
            }

            case "relatorios" -> {
                ps.setLong(1, numero(d, "afastamentoId"));
                ps.setString(2, texto(d, "arquivoRelatorio"));
                ps.setString(3, texto(d, "statusEntrega"));
                ps.setInt(4, (int) numero(d, "anoReferencia"));
                ps.setInt(5, (int) numero(d, "semestre"));
                ps.setDate(6, data(d, "dataLimiteSubmissao"));
                ps.setDate(7, data(d, "dataEntrega"));
            }


            case "alertas" -> {
                ps.setLong(1, numero(d, "pendenciaId"));
                ps.setString(2, texto(d, "mensagemAlerta"));
                ps.setInt(3, (int) numero(d, "diasAntecedencia"));
                ps.setString(4, texto(d, "statusEnvio"));
                ps.setTimestamp(5, timestamp(d, "dataEnvio"));
            }

            default -> throw new IllegalArgumentException("Entidade inválida");
        }
    }

    private static void persistirPendencia(JsonObject d,Long id) throws SQLException {
        validar("pendencias",d);
        java.sql.Date abertura=data(d,"dataAbertura"),resolucao=data(d,"dataResolucao");
        Long relatorio=texto(d,"relatorioId")==null?null:numero(d,"relatorioId");
        var pendencia=new org.example.model.Pendencia(id==null?0:id,numero(d,"afastamentoId"),relatorio,
            texto(d,"descricao"),abertura.toLocalDate(),resolucao==null?null:resolucao.toLocalDate(),texto(d,"statusPendencia"));
        new org.example.dao.PendenciaDAO().salvar(pendencia,id);
    }

    private static void validar(String entidade,JsonObject d) {
        String[] obrigatorios=switch(entidade) {
            case "servidores" -> new String[]{"nome","matricula","cpf","departamento","cargo"};
            case "afastamentos" -> new String[]{"tipo","dataInicio","dataFimPrevista","status"};
            case "relatorios" -> new String[]{"statusEntrega","dataLimiteSubmissao"};
            case "pendencias" -> new String[]{"descricao","dataAbertura","statusPendencia"};
            case "alertas" -> new String[]{"mensagemAlerta","statusEnvio"};
            default -> throw new IllegalArgumentException();
        };
        for(String campo:new String[]{"anoReferencia","semestre","diasAntecedencia","servidorId","afastamentoId","relatorioId","pendenciaId"}) {
            if(!d.has(campo)||d.get(campo).isJsonNull()) continue;
            String n=d.get(campo).getAsString();
            if(!n.matches("[0-9]+")) throw new IllegalArgumentException();
            long valor=Long.parseLong(n);
            if(valor>4294967295L) throw new IllegalArgumentException();
            if(campo.equals("anoReferencia")&&(valor<1000||valor>9999)) throw new IllegalArgumentException();
            if(campo.equals("semestre")&&(valor<1||valor>2)) throw new IllegalArgumentException();
            if(campo.equals("diasAntecedencia")&&valor>65535) throw new IllegalArgumentException();
        }
        for(String campo:obrigatorios) if(texto(d,campo)==null || texto(d,campo).isBlank()) throw new IllegalArgumentException();
        if(entidade.equals("servidores") && !texto(d,"cpf").matches("[0-9]{11}")) throw new IllegalArgumentException();
        for(String campo:new String[]{"servidorId","afastamentoId","relatorioId","pendenciaId"}) if(d.has(campo)&&!d.get(campo).isJsonNull()&&numero(d,campo)<=0) throw new IllegalArgumentException();
        for(String campo:new String[]{"nome","matricula","departamento","cargo","tipo","arquivoRelatorio","descricao","observacoes","mensagemAlerta"}) {
            int max=switch(campo) {case "nome"->150; case "matricula"->20; case "departamento","cargo","tipo"->100; case "arquivoRelatorio"->500; default->4000;};
            if(texto(d,campo)!=null && texto(d,campo).length()>max) throw new IllegalArgumentException();
        }
    }

    private static void excluir(String entidade, long id)
            throws SQLException {

        String tabela = switch (entidade) {
            case "servidores" -> "servidor";
            case "afastamentos" -> "afastamento";
            case "relatorios" -> "relatorio_semestral";
            case "pendencias" -> "pendencia";
            case "alertas" -> "alerta_prazo";
            default -> throw new IllegalArgumentException("Entidade inválida");
        };

        String coluna = switch (entidade) {
            case "servidores" -> "id_servidor";
            case "afastamentos" -> "id_afastamento";
            case "relatorios" -> "id_relatorio";
            case "pendencias" -> "id_pendencia";
            case "alertas" -> "id_alerta";
            default -> throw new IllegalArgumentException("Entidade inválida");
        };

        try (Connection c = ConexaoMySQL.conectar();
             PreparedStatement ps = c.prepareStatement(
                     "DELETE FROM " + tabela + " WHERE " + coluna + "=?")) {

            ps.setLong(1, id);
            int linhas = ps.executeUpdate();

            if (linhas == 0) {
                throw new SQLException("Registro não encontrado.");
            }
        }
    }

    private static JsonObject lerJson(HttpExchange ex) throws IOException {
        byte[] corpo=ex.getRequestBody().readNBytes(65537);
        if(corpo.length>65536) throw new IllegalArgumentException("Corpo muito grande");
        return JsonParser.parseString(new String(corpo, StandardCharsets.UTF_8)).getAsJsonObject();
    }

    private static String texto(JsonObject d, String campo) {
        return d.has(campo) && !d.get(campo).isJsonNull()
                ? d.get(campo).getAsString() : null;
    }

    private static long numero(JsonObject d, String campo) {
        return d.get(campo).getAsLong();
    }

    private static java.sql.Date data(JsonObject d, String campo) {
        String valor = texto(d, campo);
        return valor == null || valor.isBlank()
                ? null : java.sql.Date.valueOf(java.time.LocalDate.parse(valor));
    }

    private static Timestamp timestamp(JsonObject d, String campo) {
        String valor = texto(d, campo);
        return valor == null || valor.isBlank()
                ? null : Timestamp.valueOf(valor.replace("T", " "));
    }

    private static void setLongNullable(
            PreparedStatement ps, int pos, JsonObject d, String campo)
            throws SQLException {

        if (!d.has(campo) || d.get(campo).isJsonNull()) {
            ps.setNull(pos, Types.BIGINT);
        } else {
            ps.setLong(pos, d.get(campo).getAsLong());
        }
    }

    private static void responder(
            HttpExchange ex, int status, String conteudo, String tipo)
            throws IOException {

        byte[] bytes = conteudo.getBytes(StandardCharsets.UTF_8);

        ex.getResponseHeaders().set("Content-Type", tipo);
        ex.sendResponseHeaders(status, bytes.length);

        try (OutputStream saida = ex.getResponseBody()) {
            saida.write(bytes);
        }
    }
}
