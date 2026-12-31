package com.campus.market.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.market.common.exception.BizException;
import com.campus.market.common.exception.ErrorCode;
import com.campus.market.entity.Product;
import com.campus.market.mapper.CategoryMapper;
import com.campus.market.mapper.ProductMapper;
import com.campus.market.service.impl.ProductServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 商品归属、状态与下架边界单元测试（不依赖数据库）
 * 对应笔记：交易闭环 3.1/5.2；审查单①运行证据
 */
@ExtendWith(MockitoExtension.class)
class ProductServiceImplTest {

    @Mock
    private ProductMapper productMapper;
    @Mock
    private CategoryMapper categoryMapper;
    @Mock
    private CategoryService categoryService;

    private ProductServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new ProductServiceImpl(categoryService, categoryMapper);
        ReflectionTestUtils.setField(service, "baseMapper", productMapper);
    }

    private Product sample(Long sellerId, String status) {
        Product p = new Product();
        p.setId(10L);
        p.setTitle("降噪蓝牙耳机");
        p.setCategoryId(1L);
        p.setPrice(new BigDecimal("199.00"));
        p.setConditionLabel("九成新");
        p.setSellerId(sellerId);
        p.setStatus(status);
        p.setCreatedAt(LocalDateTime.of(2026, 9, 2, 10, 15));
        return p;
    }

    @Test
    void create_shouldIgnoreClientSellerIdAndStatus() {
        Product input = sample(2L, "已售出");
        input.setId(null);
        org.mockito.Mockito.doAnswer(invocation -> {
            invocation.getArgument(0, Product.class).setId(99L);
            return 1;
        }).when(productMapper).insert(any(Product.class));
        when(productMapper.findDetailView(99L)).thenReturn(sample(1L, "在售"));

        Product result = service.create(input, 1L);

        ArgumentCaptor<Product> captor = ArgumentCaptor.forClass(Product.class);
        verify(productMapper).insert(captor.capture());
        assertEquals(1L, captor.getValue().getSellerId());
        assertEquals("在售", captor.getValue().getStatus());
        assertEquals("在售", result.getStatus());
    }

    @Test
    void update_otherUser_shouldThrow403() {
        when(productMapper.findDetailView(10L)).thenReturn(sample(1L, "在售"));
        Product input = sample(2L, "在售");

        BizException ex = assertThrows(BizException.class, () -> service.update(input, 2L));
        assertEquals(ErrorCode.FORBIDDEN, ex.getCode());
        verify(productMapper, never()).updateById(any(Product.class));
    }

    @Test
    void update_shouldKeepStatusSellerIdAndCreatedAt() {
        Product existing = sample(1L, "已锁定");
        when(productMapper.findDetailView(10L)).thenReturn(existing);
        Product malicious = sample(2L, "在售");
        malicious.setCreatedAt(LocalDateTime.of(2030, 1, 1, 0, 0));

        service.update(malicious, 1L);

        ArgumentCaptor<Product> captor = ArgumentCaptor.forClass(Product.class);
        verify(productMapper).updateById(captor.capture());
        assertEquals("已锁定", captor.getValue().getStatus());
        assertEquals(1L, captor.getValue().getSellerId());
        assertEquals(existing.getCreatedAt(), captor.getValue().getCreatedAt());
    }

    @Test
    void offShelf_nonOnSaleStatus_shouldThrow409() {
        when(productMapper.findDetailView(10L)).thenReturn(sample(1L, "已锁定"));
        assertEquals(ErrorCode.CONFLICT,
                assertThrows(BizException.class, () -> service.offShelf(10L, 1L)).getCode());
        verify(productMapper, never()).compareAndSetStatus(anyLong(), anyString(), anyString());
    }

    @Test
    void offShelf_withActiveOrder_shouldThrow409() {
        when(productMapper.findDetailView(10L)).thenReturn(sample(1L, "在售"));
        when(productMapper.countActiveOrders(10L)).thenReturn(1);
        assertEquals(ErrorCode.CONFLICT,
                assertThrows(BizException.class, () -> service.offShelf(10L, 1L)).getCode());
    }

    @Test
    void offShelf_compareAndSetFailed_shouldThrow409() {
        when(productMapper.findDetailView(10L)).thenReturn(sample(1L, "在售"));
        when(productMapper.countActiveOrders(10L)).thenReturn(0);
        when(productMapper.compareAndSetStatus(10L, "在售", "已下架")).thenReturn(0);
        assertEquals(ErrorCode.CONFLICT,
                assertThrows(BizException.class, () -> service.offShelf(10L, 1L)).getCode());
    }

    @Test
    void offShelf_success_shouldUseAtomicStatusUpdate() {
        when(productMapper.findDetailView(10L)).thenReturn(sample(1L, "在售"));
        when(productMapper.countActiveOrders(10L)).thenReturn(0);
        when(productMapper.compareAndSetStatus(10L, "在售", "已下架")).thenReturn(1);

        service.offShelf(10L, 1L);

        verify(productMapper).compareAndSetStatus(10L, "在售", "已下架");
    }

    @Test
    void delete_otherUserOrActiveOrder_shouldThrow() {
        when(productMapper.findDetailView(10L)).thenReturn(sample(1L, "在售"));
        assertEquals(ErrorCode.FORBIDDEN,
                assertThrows(BizException.class, () -> service.delete(10L, 2L)).getCode());
        when(productMapper.countActiveOrders(10L)).thenReturn(1);
        assertEquals(ErrorCode.CONFLICT,
                assertThrows(BizException.class, () -> service.delete(10L, 1L)).getCode());
        verify(productMapper, never()).deleteById(anyLong());
    }

    @Test
    void pageMyProducts_shouldForceCurrentUserAsSellerId() {
        when(productMapper.pageProductView(any(), isNull(), isNull(), anyLong(), isNull()))
                .thenReturn(new Page<>(1, 5));

        service.pageMyProducts(1, 5, null, null, 1L);

        verify(productMapper).pageProductView(any(Page.class), isNull(), isNull(), eq(1L), isNull());
    }
}
