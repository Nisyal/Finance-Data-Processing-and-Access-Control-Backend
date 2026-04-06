package com.finance.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.CompoundIndexes;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "financialrecords")
@CompoundIndexes({
    @CompoundIndex(name = "user_date_idx", def = "{'user': 1, 'date': -1}"),
    @CompoundIndex(name = "user_type_idx", def = "{'user': 1, 'type': 1}"),
    @CompoundIndex(name = "user_category_idx", def = "{'user': 1, 'category': 1}")
})
public class FinancialRecord {

    @Id
    private String id;

    private String user; // Equivalent to mongoose.Schema.Types.ObjectId ref 'User'
    
    private Double amount;
    
    private String type; // 'income', 'expense'
    
    @Builder.Default
    private String category = "other";
    
    @Builder.Default
    private LocalDateTime date = LocalDateTime.now();
    
    private String description;

    @CreatedDate
    private LocalDateTime createdAt;
    
    @LastModifiedDate
    private LocalDateTime updatedAt;
}
