package com.buy01.mediaservice.repository;

import com.buy01.mediaservice.model.Media;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface MediaRepository extends MongoRepository<Media, String> {
    List<Media> findBySellerId(String sellerId);
    List<Media> findByProductId(String productId);
}
