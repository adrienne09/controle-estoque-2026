package com.curso.estoque2026.application;

import com.curso.estoque2026.domain.CategoriaBebida;
import com.curso.estoque2026.domain.Bebida;
import com.curso.estoque2026.repository.FornecedorRepository;
import com.curso.estoque2026.repository.CategoriaBebidaRepository;
import com.curso.estoque2026.repository.BebidaRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BebidaServiceUnitTest {

    @Mock
    private BebidaRepository bebidaRepository;

    @Mock
    private CategoriaBebidaRepository categoriaRepository;

    @Mock
    private FornecedorRepository fornecedorRepository;

    @Mock
    private EntityManager entityManager;

    @InjectMocks
    private BebidaService service;

    @Test
    void deveAlterarDadosECategoriaDoBebida() {
        CategoriaBebida categoriaOriginal = new CategoriaBebida("Categoria original");
        CategoriaBebida novoCategoria = new CategoriaBebida("Novo categoria");
        Bebida bebida = novoBebida();
        categoriaOriginal.adicionarBebida(bebida);
        when(bebidaRepository.buscarPorIdComRelacionamentos(1L))
                .thenReturn(Optional.of(bebida));
        when(categoriaRepository.findById(2L)).thenReturn(Optional.of(novoCategoria));

        Bebida alterado = service.alterar(
                1L,
                "Descrição alterada",
                new BigDecimal("75.90"),
                new BigDecimal("3.000"),
                2L,
                null);

        assertEquals("Descrição alterada", alterado.getDescricao());
        assertEquals(novoCategoria, alterado.getCategoria());
        assertEquals(0, categoriaOriginal.getBebidas().size());
        assertEquals(1, novoCategoria.getBebidas().size());
    }

    @Test
    void naoDeveRetirarQuantidadeMaiorQueOSaldo() {
        Bebida bebida = novoBebida();
        when(bebidaRepository.buscarPorIdComRelacionamentos(1L))
                .thenReturn(Optional.of(bebida));

        assertThrows(
                IllegalArgumentException.class,
                () -> service.retirarEstoque(1L, new BigDecimal("10.001")));
        assertEquals(0, new BigDecimal("10.000").compareTo(bebida.getSaldoEstoque()));
    }

    @Test
    void deveRejeitarOrdenacaoNaoPermitida() {
        PageRequest pagina = PageRequest.of(
                0,
                20,
                Sort.by("fornecedor.razaoSocial"));

        assertThrows(
                IllegalArgumentException.class,
                () -> service.pesquisar(null, null, null, null, null, pagina));
    }

    private Bebida novoBebida() {
        return new Bebida(
                "UNIT-001",
                "Bebida unitário",
                new BigDecimal("10.000"),
                new BigDecimal("49.90"),
                new BigDecimal("2.000"),
                LocalDate.of(2026, 9, 29));
    }
}
