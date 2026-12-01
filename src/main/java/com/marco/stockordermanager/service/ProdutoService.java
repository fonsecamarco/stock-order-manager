package com.marco.stockordermanager.service;

import com.marco.stockordermanager.config.CacheNames;
import com.marco.stockordermanager.dto.ProdutoRequestDTO;
import com.marco.stockordermanager.exceptions.RegraDeNegocioException;
import com.marco.stockordermanager.exceptions.ResourceNotFoundException;
import com.marco.stockordermanager.model.Produto;
import com.marco.stockordermanager.repository.ProdutoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ProdutoService {

    private final ProdutoRepository produtoRepository;

    @Transactional(readOnly = true)
    @Cacheable(cacheNames = CacheNames.PRODUTOS, key = "'todos'")
    public List<Produto> listAll() {
        return produtoRepository.findAll();
    }

    @Transactional(readOnly = true)
    @Cacheable(cacheNames = CacheNames.PRODUTOS, key = "#id")
    public Produto findById(Long id) {
        return produtoRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(id));
    }

    @Transactional
    public Produto findByIdForUpdate(Long id) {
        return produtoRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException(id));
    }

    @Transactional
    @CacheEvict(cacheNames = CacheNames.PRODUTOS, allEntries = true)
    public Produto save(ProdutoRequestDTO dto) {

        if (produtoRepository.existsByNome(dto.nome())) {
            throw new RegraDeNegocioException("Já existe um produto cadastrado com esse nome.");
        }

        Produto produto = new Produto();
        produto.setNome(dto.nome());
        produto.setPreco(dto.preco());
        produto.setQuantidadeEstoque(dto.quantidadeEstoque());

        return produtoRepository.save(produto);
    }

    @Transactional
    @CacheEvict(cacheNames = CacheNames.PRODUTOS, allEntries = true)
    public Produto update(Long id, ProdutoRequestDTO dto) {
        Produto produtoExistente = findByIdForUpdate(id);

        if (produtoRepository.existsByNomeAndIdNot(dto.nome(), id)) {
            throw new RegraDeNegocioException("Já existe outro produto cadastrado com esse nome.");
        }
        produtoExistente.setNome(dto.nome());
        produtoExistente.setPreco(dto.preco());
        produtoExistente.setQuantidadeEstoque(dto.quantidadeEstoque());

        return produtoRepository.save(produtoExistente);
    }

    @Transactional
    @CacheEvict(cacheNames = CacheNames.PRODUTOS, allEntries = true)
    public void delete(Long id) {
        Produto produto = findById(id);
        produtoRepository.delete(produto);
    }

    @Transactional
    @CacheEvict(cacheNames = CacheNames.PRODUTOS, allEntries = true)
    public Produto darBaixaEstoque(Long id, Integer quantidade) {
        validarQuantidade(quantidade, "baixa");

        Produto produto = findByIdForUpdate(id);

        if (produto.getQuantidadeEstoque() < quantidade) {
            throw new RegraDeNegocioException("Estoque insuficiente.");
        }

        produto.setQuantidadeEstoque(produto.getQuantidadeEstoque() - quantidade);
        return produtoRepository.save(produto);
    }

    @Transactional
    @CacheEvict(cacheNames = CacheNames.PRODUTOS, allEntries = true)
    public Produto reporEstoque(Long id, Integer quantidade) {
        validarQuantidade(quantidade, "reposição");

        Produto produto = findByIdForUpdate(id);
        produto.setQuantidadeEstoque(produto.getQuantidadeEstoque() + quantidade);

        return produtoRepository.save(produto);
    }

    private void validarQuantidade(Integer quantidade, String operacao) {
        if (quantidade == null || quantidade <= 0) {
            throw new RegraDeNegocioException(
                    "A quantidade para " + operacao + " deve ser maior que zero.");
        }
    }
}
