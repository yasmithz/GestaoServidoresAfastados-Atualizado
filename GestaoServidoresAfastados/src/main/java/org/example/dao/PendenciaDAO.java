package org.example.dao;

import br.edu.ifpa.gestaoescola.database.ConexaoMySQL;
import org.example.model.Pendencia;
import java.sql.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class PendenciaDAO {
    public void cadastrar(Pendencia pendencia) throws SQLException { salvar(pendencia, null); }

    public long salvar(Pendencia pendencia, Long id) throws SQLException {
        try (Connection c = ConexaoMySQL.conectar()) {
            c.setAutoCommit(false);
            try {
                long salvo = gravar(c, pendencia, id);
                c.commit();
                return salvo;
            } catch (SQLException | RuntimeException e) {
                c.rollback();
                throw e;
            }
        }
    }

    private long gravar(Connection c, Pendencia p, Long id) throws SQLException {
        if (id != null) {
            // Retirar o vinculo antigo dentro da transacao permite trocar afastamento e relatorio juntos.
            try (var ps = c.prepareStatement("DELETE FROM pendencia_relatorio WHERE id_pendencia=?")) {
                ps.setLong(1,id); ps.executeUpdate();
            }
        }
        String sql = id == null
            ? "INSERT INTO pendencia(id_afastamento,descricao,data_abertura,data_resolucao,status_pendencia) VALUES(?,?,?,?,?)"
            : "UPDATE pendencia SET id_afastamento=?,descricao=?,data_abertura=?,data_resolucao=?,status_pendencia=? WHERE id_pendencia=?";
        long salvo;
        try (var ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1,p.getIdAfastamento()); ps.setString(2,p.getDescricao());
            ps.setObject(3,p.getDataAbertura()); ps.setObject(4,p.getDataResolucao()); ps.setString(5,p.getStatusPendencia());
            if(id != null) ps.setLong(6,id);
            if(ps.executeUpdate()!=1) throw new SQLException("Pendencia nao encontrada.");
            if(id != null) salvo=id;
            else try(var rs=ps.getGeneratedKeys()) {
                if(!rs.next()) throw new SQLException("ID nao retornado.");
                salvo=rs.getLong(1);
            }
        }
        if(p.getIdRelatorio()!=null) {
            try(var ps=c.prepareStatement("INSERT INTO pendencia_relatorio(id_pendencia,id_relatorio) VALUES(?,?)")) {
                ps.setLong(1,salvo); ps.setLong(2,p.getIdRelatorio()); ps.executeUpdate();
            }
        }
        return salvo;
    }

    public void abrirPorRelatorio(long idRelatorio, String descricao, LocalDate data) throws SQLException {
        try(var c=ConexaoMySQL.conectar()) {
            c.setAutoCommit(false);
            try {
                long afastamento;
                try(var ps=c.prepareStatement("SELECT id_afastamento FROM relatorio_semestral WHERE id_relatorio=? FOR UPDATE")) {
                    ps.setLong(1,idRelatorio);
                    try(var rs=ps.executeQuery()) {
                        if(!rs.next()) throw new SQLException("Relatorio nao encontrado.");
                        afastamento=rs.getLong(1);
                    }
                }
                gravar(c,new Pendencia(0,afastamento,idRelatorio,descricao,data,null,"ABERTA"),null);
                c.commit();
            } catch(SQLException | RuntimeException e) { c.rollback(); throw e; }
        }
    }

    public List<Pendencia> listarTodos() throws SQLException {
        var lista=new ArrayList<Pendencia>();
        String sql="SELECT p.*,pr.id_relatorio FROM pendencia p LEFT JOIN pendencia_relatorio pr ON pr.id_pendencia=p.id_pendencia ORDER BY p.data_abertura,p.id_pendencia";
        try(var c=ConexaoMySQL.conectar();var ps=c.prepareStatement(sql);var rs=ps.executeQuery()) {
            while(rs.next()) {
                long rel=rs.getLong("id_relatorio"); Long opcional=rs.wasNull()?null:rel;
                lista.add(new Pendencia(rs.getLong("id_pendencia"),rs.getLong("id_afastamento"),opcional,
                    rs.getString("descricao"),rs.getObject("data_abertura",LocalDate.class),
                    rs.getObject("data_resolucao",LocalDate.class),rs.getString("status_pendencia")));
            }
        }
        return lista;
    }
}
