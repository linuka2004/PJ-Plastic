package com.pjplastic.pjplastic_backend.service.impl;

import com.pjplastic.pjplastic_backend.dto.CartDtos;
import com.pjplastic.pjplastic_backend.entity.*;
import com.pjplastic.pjplastic_backend.repository.CartItemRepository;
import com.pjplastic.pjplastic_backend.repository.CartRepository;
import com.pjplastic.pjplastic_backend.repository.ProductRepository;
import com.pjplastic.pjplastic_backend.repository.UserRepository;
import com.pjplastic.pjplastic_backend.service.CartService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
public class CartServiceImpl implements CartService {

    private final CartRepository cartRepository;
    private final CartItemRepository cartItemRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;

    public CartServiceImpl(CartRepository cartRepository, CartItemRepository cartItemRepository, ProductRepository productRepository, UserRepository userRepository) {
        this.cartRepository = cartRepository;
        this.cartItemRepository = cartItemRepository;
        this.productRepository = productRepository;
        this.userRepository = userRepository;
    }

    private CartEntity getOrCreateCart(Long userId) {
        UserEntity user = userRepository.findById(userId).orElseThrow(() -> new RuntimeException("User not found"));
        return cartRepository.findByUser(user).orElseGet(() -> {
            CartEntity c = new CartEntity();
            c.setUser(user);
            return cartRepository.save(c);
        });
    }

    private CartDtos.CartResponse toDto(CartEntity cart) {
        CartDtos.CartResponse dto = new CartDtos.CartResponse();
        dto.id = cart.getId();
        dto.userId = cart.getUser().getId();
        double subtotal = 0.0;
        for (CartItemEntity it : cart.getItems()) {
            CartDtos.CartItem ci = new CartDtos.CartItem();
            ci.productId = it.getProduct().getId();
            ci.name = it.getProduct().getName();
            Double price = it.getProduct().getPrice() != null ? it.getProduct().getPrice().doubleValue() : 0.0;
            ci.price = price;
            ci.quantity = it.getQuantity();
            subtotal += price * it.getQuantity();
            dto.items.add(ci);
        }
        dto.subtotal = subtotal;
        return dto;
    }

    @Override
    @Transactional(readOnly = true)
    public CartDtos.CartResponse getCartForUser(Long userId) {
        CartEntity cart = getOrCreateCart(userId);
        cart.getItems().size();
        return toDto(cart);
    }

    @Override
    @Transactional
    public CartDtos.CartResponse addItem(Long userId, Long productId, Integer quantity) {
        if (quantity == null || quantity <= 0) quantity = 1;
        CartEntity cart = getOrCreateCart(userId);
        ProductEntity product = productRepository.findById(productId).orElseThrow(() -> new RuntimeException("Product not found"));
        Optional<CartItemEntity> existing = cartItemRepository.findByCartAndProduct(cart, product);
        CartItemEntity item;
        if (existing.isPresent()) {
            item = existing.get();
            item.setQuantity(item.getQuantity() + quantity);
        } else {
            item = new CartItemEntity();
            item.setCart(cart);
            item.setProduct(product);
            item.setQuantity(quantity);
        }
        cartItemRepository.save(item);
        return getCartForUser(userId);
    }

    @Override
    @Transactional
    public CartDtos.CartResponse updateItem(Long userId, Long productId, Integer quantity) {
        CartEntity cart = getOrCreateCart(userId);
        ProductEntity product = productRepository.findById(productId).orElseThrow(() -> new RuntimeException("Product not found"));
        Optional<CartItemEntity> existing = cartItemRepository.findByCartAndProduct(cart, product);
        if (existing.isEmpty()) {
            if (quantity == null || quantity <= 0) return getCartForUser(userId);
            return addItem(userId, productId, quantity);
        }
        CartItemEntity item = existing.get();
        if (quantity == null || quantity <= 0) {
            cartItemRepository.delete(item);
        } else {
            item.setQuantity(quantity);
            cartItemRepository.save(item);
        }
        return getCartForUser(userId);
    }

    @Override
    @Transactional
    public CartDtos.CartResponse removeItem(Long userId, Long productId) {
        CartEntity cart = getOrCreateCart(userId);
        ProductEntity product = productRepository.findById(productId).orElseThrow(() -> new RuntimeException("Product not found"));
        cartItemRepository.deleteByCartAndProduct(cart, product);
        return getCartForUser(userId);
    }

    @Override
    @Transactional
    public void clearCart(Long userId) {
        CartEntity cart = getOrCreateCart(userId);
        cart.getItems().clear();
        cartRepository.save(cart);
    }
}
