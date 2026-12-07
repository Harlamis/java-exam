package com.harlamis.service;

import com.harlamis.dto.OrderRequest;
import com.harlamis.dto.OrderResponse;
import com.harlamis.exception.OrderNotFoundException;
import com.harlamis.model.Order;
import com.harlamis.model.SubscriptionTier;
import com.harlamis.model.UserProfile;
import com.harlamis.repository.OrderRepository;
import com.harlamis.repository.UserProfileRepository;
import com.harlamis.security.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

// 📝 Для екзамену (Питання 16, пізніше): @Transactional(readOnly = true) на класі + @Transactional на методах,
//   що пишуть, — типовий патерн. updateOrder зберігає зміни без save(), бо Hibernate при коміті порівнює сутність
//   зі знімком (dirty checking) і сам робить UPDATE.
// 📝 Чому сервіс приймає CurrentUser, а не лізе в SecurityContextHolder: у unit-тесті (Тема 2) достатньо
//   new CurrentUser("id", "bob", Set.of("USER")), без налаштування контексту безпеки.
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class OrderService {
    private final OrderRepository orderRepository;
    private final UserProfileRepository userProfileRepository;

    public List<OrderResponse> getMyOrders(CurrentUser user) {
        return orderRepository.findAllByOwnerId(user.id()).stream()
                .map(OrderResponse::from)
                .toList();
    }

    public OrderResponse getOrder(Long id, CurrentUser user) {
        return OrderResponse.from(findAccessibleOrder(id, user));
    }

    public SubscriptionTier getMyTier(CurrentUser user) {
        return userProfileRepository
                .findById(user.id())
                .map(UserProfile::getSubscriptionTier)
                .orElse(SubscriptionTier.FREE);
    }

    // 📝 Питання 6: @PreAuthorize працює лише з @EnableMethodSecurity і лише при виклику ЗЗОВНІ, через проксі.
    //   this.countOrders() усередині класу проксі обходить (Тема 5, self-invocation).
    //   Навіщо, якщо є URL-правило? Defense in depth: URL-правило захищає лише HTTP-вхід.
    @PreAuthorize("hasRole('ADMIN')")
    public long countOrders() {
        return orderRepository.count();
    }

    @Transactional
    public OrderResponse createOrder(OrderRequest request, CurrentUser user) {
        Order order = new Order(user.id(), request.description(), request.amount());
        return OrderResponse.from(orderRepository.save(order));
    }

    @Transactional
    public OrderResponse updateOrder(Long id, OrderRequest request, CurrentUser user) {
        Order order = findAccessibleOrder(id, user);
        order.setDescription(request.description());
        order.setAmount(request.amount());
        return OrderResponse.from(order);
    }

    @Transactional
    public void deleteOrder(Long id, CurrentUser user) {
        orderRepository.delete(findAccessibleOrder(id, user));
    }

    // ✅ Ви обрали варіант «чуже замовлення → 404» (не розкриваємо, що id існує). Це правильне, свідоме рішення.
    //   Через нього тест bobCannotReadAliceOrder (T1-11.2) чекає 404, а не 403.
    //
    private Order findAccessibleOrder(Long id, CurrentUser user) {
        Order order = orderRepository.findById(id).orElseThrow(() -> new OrderNotFoundException(id));
        boolean isOwner = order.getOwnerId().equals(user.id());
        if (isOwner || user.isAdmin()) {
            return order;
        }
        throw new OrderNotFoundException(id);
    }

    /*
     * 📝 Для екзамену (Питання 6):
     *   - Чому перевірка тут, а не в SecurityConfig? SecurityConfig бачить лише URL (/api/v1/orders/5), але не знає,
     *     ЧИЄ замовлення 5. Це знає лише код, який завантажив запис із БД.
     *   - Чому не в контролері? Контролер захищає лише HTTP-вхід, а сервіс можуть викликати й з інших місць.
     *   - 403 чи 404 для чужого замовлення? 403 чесніше і зручніше для аудиту. 404 безпечніше: перебираючи
     *     id = 1, 2, 3..., атакувальник не дізнається, які існують. Обидва варіанти правильні, назвіть компроміс.
     *   - Списки завжди фільтруються в SQL (findAllByOwnerId), а не в Java.
     */
}
