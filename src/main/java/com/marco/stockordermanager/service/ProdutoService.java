package com.marco.stockordermanager.service;

import com.marco.stockordermanager.dto.ProdutoRequestDTO;
import com.marco.stockordermanager.dto.ProdutoResponseDTO;
import com.marco.stockordermanager.exceptions.RegraDeNegocioException;
import com.marco.stockordermanager.exceptions.ResourceNotFoundException;
import com.marco.stockordermanager.model.Produto;
import com.marco.stockordermanager.repository.ProdutoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ProdutoService {

    private final ProdutoRepository produtoRepository;

    @Transactional(readOnly = true)
    public List<ProdutoResponseDTO> listAll() {
        return produtoRepository.findAll()
                .stream()
                .map(ProdutoResponseDTO::fromEntity)
                .toList();
    }

    @Transactional(readOnly = true)
    public ProdutoResponseDTO findById(Long id) {
        return ProdutoResponseDTO.fromEntity(buscarEntidade(id));
    }

    @Transactional
    public Produto findByIdForUpdate(Long id) {
        return produtoRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException(id));
    }

    @Transactional
    public ProdutoResponseDTO save(ProdutoRequestDTO dto) {

        if (produtoRepository.existsByNome(dto.nome())) {
            throw new RegraDeNegocioException("Já existe um produto cadastrado com esse nome.");
        }

        Produto produto = new Produto();
        produto.setNome(dto.nome());
        produto.setPreco(dto.preco());
        produto.setQuantidadeEstoque(dto.quantidadeEstoque());

        return ProdutoResponseDTO.fromEntity(produtoRepository.save(produto));
    }

    @Transactional
    public ProdutoResponseDTO update(Long id, ProdutoRequestDTO dto) {
        Produto produto = findByIdForUpdate(id);

        if (produtoRepository.existsByNomeAndIdNot(dto.nome(), id)) {
            throw new RegraDeNegocioException("Já existe outro produto cadastrado com esse nome.");
        }

        produto.setNome(dto.nome());
        produto.setPreco(dto.preco());
        produto.setQuantidadeEstoque(dto.quantidadeEstoque());

        return ProdutoResponseDTO.fromEntity(produtoRepository.save(produto));
    }

    @Transactional
    public void delete(Long id) {
        produtoRepository.delete(buscarEntidade(id));
    }

    @Transactional
    public ProdutoResponseDTO darBaixaEstoque(Long id, Integer quantidade) {
        validarQuantidade(quantidade, "baixa");

        Produto produto = findByIdForUpdate(id);

        if (produto.getQuantidadeEstoque() < quantidade) {
            throw new RegraDeNegocioException("Estoque insuficiente.");
        }

        produto.setQuantidadeEstoque(produto.getQuantidadeEstoque() - quantidade);
        return ProdutoResponseDTO.fromEntity(produtoRepository.save(produto));
    }

    @Transactional
    public ProdutoResponseDTO reporEstoque(Long id, Integer quantidade) {
        validarQuantidade(quantidade, "reposição");

        Produto produto = adicionarAoEstoque(id, quantidade);
        return ProdutoResponseDTO.fromEntity(produtoRepository.save(produto));
    }

    Produto adicionarAoEstoque(Long id, int quantidade) {
        Produto produto = findByIdForUpdate(id);
        long novoEstoque = (long) produto.getQuantidadeEstoque() + quantidade;
        if (novoEstoque > Integer.MAX_VALUE) {
            throw new RegraDeNegocioException(
                    "O estoque excederia o limite de " + Integer.MAX_VALUE + " unidades.");
        }

        produto.setQuantidadeEstoque((int) novoEstoque);
        return produto;
    }

    private Produto buscarEntidade(Long id) {
        return produtoRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(id));
    }

    private void validarQuantidade(Integer quantidade, String operacao) {
        if (quantidade == null || quantidade <= 0) {
            throw new RegraDeNegocioException(
                    "A quantidade para " + operacao + " deve ser maior que zero.");
        }
    }
}
