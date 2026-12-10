package com.mrtovo.backend.controller;

import com.mrtovo.backend.entity.Stock;
import com.mrtovo.backend.service.StockService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/stocks")
public class StockController {

    private final StockService stockService;

    public StockController(StockService stockService) {
        this.stockService = stockService;
    }

    @GetMapping
    public List<Stock> getAllStocks() {
        return stockService.getAllStocks();
    }

    @GetMapping("/produits/{produitId}")
    public Stock getStockByProduitId(@PathVariable("produitId") Long produitId) {
        return stockService.getStockByProduitId(produitId);
    }

    @PostMapping("/demandes/{demandeAchatId}/verifier")
    public void checkStockForProduct(@PathVariable("demandeAchatId") Long demandeAchatId) {
        stockService.checkStockForProduct(demandeAchatId);
    }
}
