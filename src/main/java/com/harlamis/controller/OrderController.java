package com.harlamis.controller;

import com.harlamis.dto.OrderRequest;
import com.harlamis.dto.OrderResponse;
import com.harlamis.model.SubscriptionTier;
import com.harlamis.security.CurrentUser;
import com.harlamis.service.OrderService;
import com.harlamis.service.UserProfileService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.List;

// ✅ @AuthenticationPrincipal CurrentUser — правильно. Spring бере Authentication із SecurityContextHolder
//   і віддає в параметр його getPrincipal(), тобто CurrentUser, якого створив ваш конвертер.
//

// 📝 Для екзамену: "/my" і "/{id}" не конфліктують. Spring обирає НАЙКОНКРЕТНІШИЙ шаблон: точний шлях "/my"
//   має пріоритет над шаблоном зі змінною "/{id}".
@RestController
@RequestMapping("/api/v1/orders")
@RequiredArgsConstructor
public class OrderController {
    private final OrderService orderService;
    private final UserProfileService userProfileService;

    @GetMapping("/my")
    public List<OrderResponse> getOrders(@AuthenticationPrincipal CurrentUser currentUser) {
        return orderService.getMyOrders(currentUser);
    }

    @GetMapping("/{id}")
    public OrderResponse getOrder(@PathVariable Long id, @AuthenticationPrincipal CurrentUser currentUser) {
        return orderService.getOrder(id, currentUser);
    }

    // TODO [T2-7] тариф через UserProfileService → tutorial/task-2-security-ii/T2-7-user-profile-provisioning.md
    @GetMapping("/my/tier")
    public SubscriptionTier getMyTier(@AuthenticationPrincipal CurrentUser currentUser) {
        return userProfileService.getOrCreate(currentUser).getSubscriptionTier();
    }

    // ✅ 201 Created + заголовок Location — правильний REST.
    @PostMapping
    public ResponseEntity<OrderResponse> createOrder(
            @Valid @RequestBody OrderRequest request, @AuthenticationPrincipal CurrentUser currentUser) {
        OrderResponse created = orderService.createOrder(request, currentUser);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri();
        return ResponseEntity.created(location).body(created);
    }

    @PutMapping("/{id}")
    public OrderResponse updateOrder(
            @PathVariable Long id,
            @Valid @RequestBody OrderRequest request,
            @AuthenticationPrincipal CurrentUser currentUser) {
        return orderService.updateOrder(id, request, currentUser);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteOrder(@PathVariable Long id, @AuthenticationPrincipal CurrentUser currentUser) {
        orderService.deleteOrder(id, currentUser);
        return ResponseEntity.noContent().build();
    }
}
