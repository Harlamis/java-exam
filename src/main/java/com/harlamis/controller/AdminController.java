package com.harlamis.controller;

import com.harlamis.dto.StatsResponse;
import com.harlamis.service.OrderService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// 📝 Питання 6: перевірки ролі тут немає навмисно. Вона на двох рівнях:
//   - URL:   SecurityConfig → requestMatchers(<шлях адмінки>).hasRole("ADMIN")
//   - метод: @PreAuthorize("hasRole('ADMIN')") на OrderService.countOrders()
//   Якщо countOrders() викличе фонове завдання (не HTTP), спрацює лише другий рівень.
@RestController
@RequestMapping("/api/v1/admin")
@RequiredArgsConstructor
public class AdminController {
    private final OrderService orderService;

    @GetMapping("/stats")
    public StatsResponse stats() {
        return new StatsResponse(orderService.countOrders());
    }
}
