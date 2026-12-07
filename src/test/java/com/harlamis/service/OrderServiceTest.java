package com.harlamis.service;

import com.harlamis.dto.OrderRequest;
import com.harlamis.dto.OrderResponse;
import com.harlamis.exception.OrderNotFoundException;
import com.harlamis.model.Order;
import com.harlamis.repository.OrderRepository;
import com.harlamis.security.CurrentUser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {
    private final CurrentUser alice = new CurrentUser("id-alice", "Alice", Set.of("USER"));
    private final CurrentUser bob = new CurrentUser("id-bob", "Bob", Set.of("USER"));
    private final CurrentUser admin = new CurrentUser("id-admin", "Admin", Set.of("ADMIN", "USER"));

    @Mock
    private OrderRepository orderRepository;

    @InjectMocks
    private OrderService orderService;

    @Captor
    private ArgumentCaptor<Order> orderCaptor;

    @Test
    void getOrder_ownOrder_returnsIt() {
        // given
        Order order = new Order("id-alice", "Book", new BigDecimal("10.00"));
        order.setId(1L);
        when(orderRepository.findById(1L)).thenReturn(Optional.of(order));

        // when
        OrderResponse response = orderService.getOrder(1L, alice);

        // then
        assertThat(response.id()).isEqualTo(1L);
        assertThat(response.description()).isEqualTo("Book");
    }

    @Test
    void getOrder_nonexistentOrder_throwsOrderNotFoundException() {
        // Act & Assert
        assertThatThrownBy(() -> orderService.getOrder(99L, alice))
                .isInstanceOf(OrderNotFoundException.class)
                .hasMessageContaining("99");
    }

    @Test
    void getOrder_notOwnOrder_throwsOrderNotFoundException() {
        // Arrange
        Order order = new Order("id-bob", "PlayStation", new BigDecimal("100.00"));
        order.setId(1L);
        when(orderRepository.findById(1L)).thenReturn(Optional.of(order));

        // Act & Assert
        assertThatThrownBy(() -> orderService.getOrder(1L, alice)).isInstanceOf(OrderNotFoundException.class);
    }

    @Test
    void getOrder_notOwnOrderAndAdminUser_returnsOrder() {
        Order order = new Order("id-bob", "PlayStation", new BigDecimal("100.00"));
        order.setId(1L);
        when(orderRepository.findById(1L)).thenReturn(Optional.of(order));

        // Act
        OrderResponse response = orderService.getOrder(1L, admin);

        // Assert
        assertThat(response.id()).isEqualTo(1L);
        assertThat(response.description()).isEqualTo("PlayStation");
        assertThat(response.amount()).isEqualTo(new BigDecimal("100.00"));
    }

    @Test
    void createOrder_orderRequest_createsOrder() {
        OrderRequest request = new OrderRequest("PlayStation", new BigDecimal("100.00"));
        when(orderRepository.save(any(Order.class))).thenAnswer(invocation -> invocation.getArgument(0));
        orderService.createOrder(request, alice);
        verify(orderRepository).save(orderCaptor.capture());
        assertThat(orderCaptor.getValue().getOwnerId()).isEqualTo(alice.id());
        assertThat(orderCaptor.getValue().getDescription()).isEqualTo("PlayStation");
        assertThat(orderCaptor.getValue().getAmount()).isEqualByComparingTo(new BigDecimal("100.00"));
    }

    @Test
    void deleteOrder_notOwnerAndOrder_throwsOrderNotFoundException() {
        Order order = new Order("id-bob", "PlayStation", new BigDecimal("100.00"));
        order.setId(1L);
        when(orderRepository.findById(1L)).thenReturn(Optional.of(order));
        assertThatThrownBy(() -> orderService.deleteOrder(1L, alice)).isInstanceOf(OrderNotFoundException.class);
        verify(orderRepository, never()).delete(any(Order.class));
    }
}
