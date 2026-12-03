package br.autech.springrestapi.repository;

import br.autech.springrestapi.dtos.ClienteDTO;
import br.autech.springrestapi.dtos.ClienteNuvemDTO;
import br.autech.springrestapi.model.Cliente;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface ClienteRepository extends JpaRepository<Cliente, String> {

   Optional<Cliente> findByCnpjCpf(String cnpjCpf);

   interface NomeCliente {
      String getCnpjCpf();
      String getNome();
   }

   @Query("SELECT c.cnpjCpf AS cnpjCpf, c.nome AS nome FROM Cliente c WHERE c.cnpjCpf IN :cnpjs")
   List<NomeCliente> buscarNomes(@Param("cnpjs") Collection<String> cnpjs);

   @Query(value = "select * from CLIENTES C where C.CNPJ_CPF like %:searchTerm% ", nativeQuery = true)
   Page<Cliente> searchByCnpjCpf(
      @Param("searchTerm") String searchTerm,
      Pageable pageable);

   @Query(value = "SELECT * FROM CLIENTES C WHERE UPPER(C.NOME) LIKE :searchTerm ", nativeQuery = true)
   Page<Cliente> searchByNome(@Param("searchTerm") String searchTerm, Pageable pageable);

   @Query(value = "SELECT * FROM CLIENTES c " +
      " INNER JOIN " +
      " ENDERECO e " +
      " ON " +
      " c.cod_endereco = e.cod_endereco " +
      " WHERE " +
      " e.bairro LIKE :searchTerm ORDER BY e.bairro ", nativeQuery = true)
   Page<Cliente> findAllByBairro(@Param("searchTerm") String searchTerm, Pageable pageable);

   @Query(value = "SELECT * FROM CLIENTES cli " +
      " INNER JOIN " +
      " ENDERECO e " +
      " ON " +
      " cli.cod_endereco = e.cod_endereco " +
      " INNER JOIN " +
      " CIDADE ci " +
      " ON " +
      " e.cidade_id = ci.id " +
      " where ci.nome like :searchTerm ORDER BY ci.nome ", nativeQuery = true)
   Page<Cliente> findAllByCidade(@Param("searchTerm") String searchTerm, Pageable pageable);

   List<Cliente> findAllByDiaVencimentoAndAtivoAndEmailNotNull(String diaVencimento, String ativo);

   long countByAtivo(String ativo);

   long countByBloqueadoAndAtivo(String bloqueado, String ativo);

   @Query(value = "" +
      " SELECT new br.autech.springrestapi.dtos.ClienteDTO(" +
      " c.cnpjCpf, " +
      " c.razaoSocialNome," +
      " c.nome," +
      " c.nomeResponsavel, " +
      " e.bairro," +
      " e.cidade.nome," +
      " e.cidade.estado.uf," +
      " c.telefone, " +
      " c.bloqueado," +
      " c.ativo," +
      " a.valor_total," +
      " c.diaVencimento" +
      ") FROM Cliente c " +
      " LEFT JOIN c.endereco e " +
      " LEFT JOIN c.assinatura a " +
      " WHERE c.ativo = 'S' AND c.diaVencimento LIKE :diaVencimento ")
   List<ClienteDTO> buscarResumoClienteAtivosPorDiaVencimento(String diaVencimento);

   @Query(value = "" +
      " SELECT new br.autech.springrestapi.dtos.ClienteDTO(" +
      " c.cnpjCpf, " +
      " c.razaoSocialNome," +
      " c.nome," +
      " c.nomeResponsavel, " +
      " e.bairro," +
      " cd.nome," +
      " ed.uf," +
      " c.telefone, " +
      " c.bloqueado," +
      " c.ativo," +
      " a.valor_total," +
      " c.diaVencimento" +
      ") FROM Cliente c " +
      " LEFT JOIN c.endereco e " +
      " LEFT JOIN c.assinatura a " +
      " LEFT JOIN e.cidade cd " +
      " LEFT JOIN cd.estado ed" +
      " WHERE c.cnpjCpf LIKE :termoBusca ")
   Page<ClienteDTO> buscarClienteDtoPorCnpjCpfComecando(String termoBusca, Pageable pageable);

   @Query(value = "" +
      " SELECT new br.autech.springrestapi.dtos.ClienteDTO(" +
      " c.cnpjCpf, " +
      " c.razaoSocialNome," +
      " c.nome," +
      " c.nomeResponsavel, " +
      " e.bairro," +
      " cd.nome," +
      " ed.uf," +
      " c.telefone, " +
      " c.bloqueado," +
      " c.ativo," +
      " a.valor_total," +
      " c.diaVencimento" +
      ") FROM Cliente c " +
      " LEFT JOIN c.endereco e " +
      " LEFT JOIN c.assinatura a " +
      " LEFT JOIN e.cidade cd " +
      " LEFT JOIN cd.estado ed" +
      " WHERE c.nome LIKE :termoBusca ")
   Page<ClienteDTO> buscarClienteDtoPorNomeComecando(String termoBusca, Pageable pageable);

   @Query(value = "" +
      " SELECT new br.autech.springrestapi.dtos.ClienteDTO(" +
      " c.cnpjCpf, " +
      " c.razaoSocialNome," +
      " c.nome," +
      " c.nomeResponsavel, " +
      " e.bairro," +
      " cd.nome," +
      " ed.uf," +
      " c.telefone, " +
      " c.bloqueado," +
      " c.ativo," +
      " a.valor_total," +
      " c.diaVencimento" +
      ") FROM Cliente c " +
      " LEFT JOIN c.endereco e " +
      " LEFT JOIN c.assinatura a " +
      " LEFT JOIN e.cidade cd " +
      " LEFT JOIN cd.estado ed" +
      " WHERE e.bairro LIKE :termoBusca ")
   Page<ClienteDTO> buscarClienteDtoPorBairro(String termoBusca, Pageable pageable);

   @Query(value = "" +
      " SELECT new br.autech.springrestapi.dtos.ClienteDTO(" +
      " c.cnpjCpf, " +
      " c.razaoSocialNome," +
      " c.nome," +
      " c.nomeResponsavel, " +
      " e.bairro," +
      " cd.nome," +
      " ed.uf," +
      " c.telefone, " +
      " c.bloqueado," +
      " c.ativo," +
      " a.valor_total," +
      " c.diaVencimento" +
      ") FROM Cliente c " +
      " LEFT JOIN c.endereco e " +
      " LEFT JOIN c.assinatura a " +
      " LEFT JOIN e.cidade cd " +
      " LEFT JOIN cd.estado ed" +
      " WHERE e.cidade.nome LIKE :termoBusca ")
   Page<ClienteDTO> buscarClienteDtoPorCidade(String termoBusca, Pageable pageable);

   @Query(value = "" +
      " SELECT new br.autech.springrestapi.dtos.ClienteDTO(" +
      " c.cnpjCpf, " +
      " c.razaoSocialNome," +
      " c.nome," +
      " c.nomeResponsavel, " +
      " e.bairro," +
      " cd.nome," +
      " ed.uf," +
      " c.telefone, " +
      " c.bloqueado," +
      " c.ativo," +
      " a.valor_total," +
      " c.diaVencimento" +
      ") FROM Cliente c " +
      " LEFT JOIN c.endereco e " +
      " LEFT JOIN c.assinatura a " +
      " LEFT JOIN e.cidade cd " +
      " LEFT JOIN cd.estado ed" +
      " WHERE UPPER(c.razaoSocialNome) LIKE :termoBusca ")
   Page<ClienteDTO> buscarClienteDtoPorRazaoSocial(String termoBusca, Pageable pageable);

   @Query(value = "" +
      " SELECT new br.autech.springrestapi.dtos.ClienteDTO(" +
      " c.cnpjCpf, " +
      " c.razaoSocialNome," +
      " c.nome," +
      " c.nomeResponsavel, " +
      " e.bairro," +
      " cd.nome," +
      " ed.uf," +
      " c.telefone, " +
      " c.bloqueado," +
      " c.ativo," +
      " a.valor_total," +
      " c.diaVencimento" +
      ") FROM Cliente c " +
      " LEFT JOIN c.endereco e " +
      " LEFT JOIN c.assinatura a " +
      " LEFT JOIN e.cidade cd " +
      " LEFT JOIN cd.estado ed" +
      " WHERE UPPER(c.nomeResponsavel) LIKE :termoBusca ")
   Page<ClienteDTO> buscarClienteDtoPorNomeResponsavel(String termoBusca, Pageable pageable);

   // Compara so os digitos: ignora parenteses, traco, ponto, espaco e '+' gravados no telefone
   @Query(value = "" +
      " SELECT new br.autech.springrestapi.dtos.ClienteDTO(" +
      " c.cnpjCpf, " +
      " c.razaoSocialNome," +
      " c.nome," +
      " c.nomeResponsavel, " +
      " e.bairro," +
      " cd.nome," +
      " ed.uf," +
      " c.telefone, " +
      " c.bloqueado," +
      " c.ativo," +
      " a.valor_total," +
      " c.diaVencimento" +
      ") FROM Cliente c " +
      " LEFT JOIN c.endereco e " +
      " LEFT JOIN c.assinatura a " +
      " LEFT JOIN e.cidade cd " +
      " LEFT JOIN cd.estado ed" +
      " WHERE FUNCTION('REPLACE', FUNCTION('REPLACE', FUNCTION('REPLACE', FUNCTION('REPLACE'," +
      "   FUNCTION('REPLACE', FUNCTION('REPLACE', c.telefone, '(', ''), ')', ''), '-', ''), ' ', ''), '.', ''), '+', '')" +
      "   LIKE :termoBusca ")
   Page<ClienteDTO> buscarClienteDtoPorTelefone(String termoBusca, Pageable pageable);

   @Query(value = "" +
      " SELECT new br.autech.springrestapi.dtos.ClienteNuvemDTO(" +
      " c.cnpjCpf, c.nome" +
      ") FROM Cliente c WHERE c.clienteNuvem = 'S' ORDER BY c.nome ")
   List<ClienteNuvemDTO> buscarClientesNuvem();

   @Query(value = "SELECT COUNT(c.cnpjCpf) FROM Cliente c WHERE c.ativo = 'S' AND c.bloqueado = 'N' ")
   Integer numberActiveCostomers();

   @Query(value = "SELECT COUNT(c.cnpjCpf) FROM Cliente c WHERE c.ativo = 'S' AND c.bloqueado = 'S' ")
   Integer numberBlockedCustomers();

   @Query(value = "SELECT SUM(a.valor_total) FROM Assinatura a WHERE a.cliente.ativo = 'S' " +
      " AND a.status = br.autech.springrestapi.model.enums.StatusAssinatura.ATIVA ")
   BigDecimal getTotalIncome();

   @Transactional
   @Modifying
   @Query("UPDATE Cliente c SET c.clienteNuvem = 'S' WHERE c.cnpjCpf = :cnpjCpf AND c.clienteNuvem <> 'S'")
   int marcarClienteNuvem(@Param("cnpjCpf") String cnpjCpf);
}
