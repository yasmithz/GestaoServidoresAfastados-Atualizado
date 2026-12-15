package org.example;

import br.edu.ifpa.gestaoescola.database.ConexaoMySQL;
import com.sun.net.httpserver.HttpExchange;
import java.io.IOException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.HashMap;

final class AcoesPainel {
    static void atender(HttpExchange req) throws IOException {
        try (req) {
            if (!"POST".equals(req.getRequestMethod()) || !"painel".equals(req.getRequestHeaders().getFirst("X-Origem"))) {
                resposta(req, 405, "Solicitação inválida.");
                return;
            }
            try {
                var campos = new HashMap<String,String>();
                byte[] corpo = req.getRequestBody().readNBytes(16385);
                if (corpo.length > 16384) throw new IllegalArgumentException();
                for (String par : new String(corpo, StandardCharsets.UTF_8).split("&")) {
                    var partes = par.split("=", 2);
                    if (partes.length == 2) campos.put(partes[0], URLDecoder.decode(partes[1], StandardCharsets.UTF_8));
                }
                long id = Long.parseLong(campos.getOrDefault("id",""));
                String acao = req.getRequestURI().getPath();
                String sql = switch (acao) {
                    case "/acao/entrega" -> "UPDATE relatorio_semestral SET data_entrega=?, arquivo_relatorio=?, status_entrega='ENTREGUE' WHERE id_relatorio=? AND status_entrega='PENDENTE'";
                    case "/acao/abrir" -> "";
                    case "/acao/resolver" -> "UPDATE pendencia SET data_resolucao=?,status_pendencia='RESOLVIDA' WHERE id_pendencia=? AND status_pendencia IN ('ABERTA','EM_ANALISE') AND data_abertura<=?";
                    default -> throw new IllegalArgumentException();
                };
                var dia = LocalDate.parse(campos.getOrDefault("data",""));
                if (dia.isAfter(LocalDate.now())) throw new IllegalArgumentException();
                String texto = campos.getOrDefault("texto","").trim();
                boolean resolver = acao.endsWith("/resolver");
                if (!resolver && (texto.isEmpty() || (acao.endsWith("/entrega") && texto.length()>500))) throw new IllegalArgumentException();
                if(acao.equals("/acao/abrir")) {
                    new org.example.dao.PendenciaDAO().abrirPorRelatorio(id,texto,dia);
                    resposta(req,200,"Salvo.");
                    return;
                }
                try (var c = ConexaoMySQL.conectar(); var ps = c.prepareStatement(sql)) {
                    ps.setObject(1,dia);
                    if (resolver) {
                        ps.setLong(2,id);
                        ps.setObject(3,dia);
                    } else {
                        ps.setString(2,texto);
                        ps.setLong(3,id);
                    }
                    if (ps.executeUpdate()==1) resposta(req,200,"Salvo.");
                    else resposta(req,409,"Confira a data e a situação atual do registro.");
                }
            } catch (IllegalArgumentException | java.time.DateTimeException e) {
                resposta(req,400,"Confira os campos informados.");
            } catch (SQLException e) {
                e.printStackTrace();
                resposta(req,500,"Falha ao salvar no MySQL. Confira o console do IntelliJ.");
            }
        }
    }

    private static void resposta(HttpExchange req,int codigo,String texto) throws IOException {
        byte[] dados = texto.getBytes(StandardCharsets.UTF_8);
        req.getResponseHeaders().set("Content-Type","text/plain; charset=UTF-8");
        req.sendResponseHeaders(codigo,dados.length);
        req.getResponseBody().write(dados);
    }
}
