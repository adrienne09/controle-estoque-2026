package com.curso.estoque2026.application;

import com.curso.estoque2026.domain.CategoriaBebida;
import com.curso.estoque2026.repository.CategoriaBebidaRepository;
import com.curso.estoque2026.repository.BebidaRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CategoriaBebidaServiceUnitTest {

    @Mock
    private CategoriaBebidaRepository repository;

    @Mock
    private BebidaRepository bebidaRepository;

    @InjectMocks
    private CategoriaBebidaService service;

    @Test
    void deveNormalizarNomeAoAlterar() {
        CategoriaBebida categoria = new CategoriaBebida("Nome original");
        when(repository.existsByNomeIgnoreCaseAndIdNot("Nome alterado", 1L))
                .thenReturn(false);
        when(repository.findById(1L)).thenReturn(Optional.of(categoria));

        CategoriaBebida alterado = service.alterar(1L, "  Nome alterado  ");

        assertEquals("Nome alterado", alterado.getNome());
        verify(repository).existsByNomeIgnoreCaseAndIdNot("Nome alterado", 1L);
    }

    @Test
    void naoDeveExcluirCategoriaQuePossuiBebidas() {
        CategoriaBebida categoria = new CategoriaBebida("Categoria em uso");
        when(repository.findById(1L)).thenReturn(Optional.of(categoria));
        when(bebidaRepository.existsByCategoriaId(1L)).thenReturn(true);

        assertThrows(RecursoEmUsoException.class, () -> service.excluir(1L));
    }

    @Test
    void deveRejeitarOrdenacaoNaoPermitida() {
        PageRequest pagina = PageRequest.of(0, 20).withSort(
                org.springframework.data.domain.Sort.by("bebidas.descricao"));

        assertThrows(
                IllegalArgumentException.class,
                () -> service.pesquisar(null, null, pagina));
    }
}
