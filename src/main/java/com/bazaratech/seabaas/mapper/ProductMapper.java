package com.bazaratech.seabaas.mapper;

import com.bazaratech.seabaas.dto.ProductDto;
import com.bazaratech.seabaas.model.ProductModel;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.MappingTarget;
import org.mapstruct.factory.Mappers;

import java.util.List;

@Mapper
public interface ProductMapper {
    ProductMapper INSTANCE = Mappers.getMapper(ProductMapper.class);
    @BeanMapping(ignoreByDefault = true)
    ProductModel productDtoToProduct(ProductDto productDto);

    @BeanMapping(ignoreByDefault = true)
    ProductDto productToProductDto(ProductModel product);

    @BeanMapping(ignoreByDefault = true)
    void updateProductFromDto(ProductDto updatedProductDto, @MappingTarget ProductModel existingProduct);
    @BeanMapping(ignoreByDefault = true)
    List<ProductDto> productListToProductDtoList(List<ProductModel> product);
}
