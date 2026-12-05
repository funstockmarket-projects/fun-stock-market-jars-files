package modeling.trade.entity;

import jakarta.persistence.*;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import modeling.fsmUsers.userEntity.FSM_Users;
import modeling.globalEnums.ProcessingStatus;
import modeling.globalEnums.RecordStatus;
import modeling.globalEnums.YesOrNoStatusFlag;

import java.time.LocalDateTime;

import com.fasterxml.jackson.annotation.JsonIgnore;

@Entity
@Table(name = "clearing_trade_order")
@Getter
@Setter
@NoArgsConstructor
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
public class ClearingTradeOrder {

    @Id
    @EqualsAndHashCode.Include
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "clearing_id", nullable = false, updatable = false)
    private Long clearingId;
    @Column(name = "clearing_uuid", nullable = false, unique = true, length = 36, updatable = false)
    @EqualsAndHashCode.Include
    private String clearingUuid;
    @Column(name = "account_id", nullable = false)
    private Long accountId;
    @Column(name = "clearing_status_code", nullable = false, length = 10)
    @Enumerated(EnumType.STRING)
    private ProcessingStatus clearingStatusCode = ProcessingStatus.INPROGRESS;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "trade_order_id", nullable = false)
    private TradeOrder tradeOrder;
    @Column(name = "clearing_message", nullable = false, length = 255)
    private String clearingMessage = " ";
    @Enumerated(EnumType.STRING)
    @Column(name = "is_rejected_trade", nullable = false, length = 1)
    private YesOrNoStatusFlag isRejectedTrade = YesOrNoStatusFlag.N;
    @Enumerated(EnumType.STRING)
    @Column(name = "record_status", length = 10)
    private RecordStatus recordStatus = RecordStatus.ADDED;
    @Column(name = "record_created_or_modified_date_time", insertable = false, updatable = false)
    private LocalDateTime recordCreatedOrModifiedDateTime;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "account_id", referencedColumnName = "user_Id", insertable = false, updatable = false)
    @JsonIgnore 
    private FSM_Users fsmUsers;
}
