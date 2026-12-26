package com.tienlen.be.service;

import com.tienlen.be.dto.response.admin.DashboardStatsDTO;
import com.tienlen.be.repository.MatchHistoryRepository;
import com.tienlen.be.repository.NftItemRepository;
import com.tienlen.be.repository.TransactionRepository;
import com.tienlen.be.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Arrays;

@Service
@RequiredArgsConstructor
public class AdminService {

    private final UserRepository userRepository;
    private final NftItemRepository nftItemRepository;
    private final TransactionRepository transactionRepository;
    private final MatchHistoryRepository matchHistoryRepository;
    private final RoomService roomService;

    public DashboardStatsDTO getDashboardStats() {
        long totalUsers = userRepository.count();
        long activeUsers = userRepository.countByStatus("ACTIVE");
        long totalNFTs = nftItemRepository.count();
        
        Double volumeMatic = transactionRepository.sumMaticAmountByTypeInAndStatus(
                Arrays.asList("TOKEN_DEPOSIT", "AVATAR_PURCHASE_MATIC", "PURCHASE_NFT"), "SUCCESS");
        double totalVolumeMatic = volumeMatic != null ? volumeMatic : 0.0;

        long totalMatchesPlayed = matchHistoryRepository.count();
        long activeMatches = roomService.getRoomSize();

        return DashboardStatsDTO.builder()
                .totalUsers(totalUsers)
                .activeUsers(activeUsers)
                .totalNFTs(totalNFTs)
                .totalVolumeMatic(totalVolumeMatic)
                .totalMatchesPlayed(totalMatchesPlayed)
                .activeMatches(activeMatches)
                .build();
    }

    public java.util.List<com.tienlen.be.dto.response.admin.AdminUserDTO> getAllUsers() {
        return userRepository.findAll().stream().map(user -> 
            com.tienlen.be.dto.response.admin.AdminUserDTO.builder()
                .id(user.getId())
                .name(user.getName())
                .avatarUrl(user.getAvatarUrl())
                .tokenBalance(user.getTokenBalance())
                .role(user.getRole())
                .status(user.getStatus())
                .email(user.getAccount())
                .createdAt(user.getCreatedAt())
                .build()
        ).collect(java.util.stream.Collectors.toList());
    }

    public com.tienlen.be.dto.response.admin.AdminUserDTO updateUser(Long id, com.tienlen.be.dto.response.admin.AdminUserDTO dto) {
        com.tienlen.be.entity.User user = userRepository.findById(id).orElseThrow();
        if (dto.getRole() != null) user.setRole(dto.getRole());
        if (dto.getStatus() != null) user.setStatus(dto.getStatus());
        user.setTokenBalance(dto.getTokenBalance());
        userRepository.save(user);
        return dto;
    }

    public void deleteUser(Long id) {
        userRepository.deleteById(id);
    }

    public java.util.List<com.tienlen.be.dto.response.admin.AdminNftDTO> getAllNfts() {
        return nftItemRepository.findAll().stream().map(this::mapToAdminNftDTO).collect(java.util.stream.Collectors.toList());
    }

    private com.tienlen.be.dto.response.admin.AdminNftDTO mapToAdminNftDTO(com.tienlen.be.entity.NftItem nft) {
        return com.tienlen.be.dto.response.admin.AdminNftDTO.builder()
                .id(nft.getId())
                .name(nft.getName())
                .priceMatic(nft.getPriceMatic() != null ? nft.getPriceMatic().toString() : "0.0")
                .sourceKey(nft.getId() != null ? "buckets/nft-items/objects/" + nft.getId() + "/back_card.svg" : "")
                .type(nft.getType())
                .description(nft.getDescription())
                .isDefault(nft.isDefaultItem())
                .createdAt(nft.getCreatedAt())
                .build();
    }

    public com.tienlen.be.dto.response.admin.AdminNftDTO addNft(com.tienlen.be.dto.response.admin.AdminNftDTO dto) {
        com.tienlen.be.entity.NftItem nft = new com.tienlen.be.entity.NftItem();
        nft.setId(dto.getId());
        nft.setName(dto.getName());
        nft.setPriceMatic(dto.getPriceMatic() != null ? new java.math.BigDecimal(dto.getPriceMatic()) : java.math.BigDecimal.ZERO);
        nft.setType(dto.getType() != null ? dto.getType() : "STANDARD");
        nft.setDescription(dto.getDescription());
        nft.setDefaultItem(dto.isDefault());
        nft.setActive(true);
        nft.setCreatedAt(java.time.LocalDateTime.now());
        nftItemRepository.save(nft);
        return mapToAdminNftDTO(nft);
    }

    public com.tienlen.be.dto.response.admin.AdminNftDTO updateNft(Long id, com.tienlen.be.dto.response.admin.AdminNftDTO dto) {
        com.tienlen.be.entity.NftItem nft = nftItemRepository.findById(id).orElseThrow();
        if (dto.getName() != null) nft.setName(dto.getName());
        if (dto.getPriceMatic() != null) nft.setPriceMatic(new java.math.BigDecimal(dto.getPriceMatic()));
        if (dto.getType() != null) nft.setType(dto.getType());
        if (dto.getDescription() != null) nft.setDescription(dto.getDescription());
        nft.setDefaultItem(dto.isDefault());
        nftItemRepository.save(nft);
        return mapToAdminNftDTO(nft);
    }

    public void deleteNft(Long id) {
        nftItemRepository.deleteById(id);
    }

    // --- MATCHES API ---
    public java.util.List<com.tienlen.be.dto.response.admin.AdminMatchDTO> getAllMatches() {
        java.util.List<com.tienlen.be.dto.response.admin.AdminMatchDTO> allMatches = new java.util.ArrayList<>();
        
        roomService.getAllRooms().forEach(room -> {
            allMatches.add(com.tienlen.be.dto.response.admin.AdminMatchDTO.builder()
                .id("room-" + room.getRoomId())
                .roomName("Phòng " + room.getRoomId() + " PVP")
                .mode("MULTIPLAYER")
                .betAmount(room.getBetToken())
                .status(room.getStatus().name())
                .playersCount(room.getPlayers().size())
                .maxPlayers(4)
                .winnerName(null)
                .createdAt(room.getStartTime() != null ? room.getStartTime() : java.time.LocalDateTime.now())
                .build());
        });

        matchHistoryRepository.findAll().forEach(match -> {
            String mode;
            if ("PVP".equals(match.getRoomType())) {
                mode = "MULTIPLAYER";
            } else if ("PVB".equals(match.getRoomType())) {
                mode = "BOT";
            } else {
                mode = match.getRoomType();
            }

            allMatches.add(com.tienlen.be.dto.response.admin.AdminMatchDTO.builder()
                .id("match-" + match.getId())
                .roomName("Trận " + match.getId() + " " + ("MULTIPLAYER".equals(mode) ? "PVP" : ("BOT".equals(mode) ? "PVB" : mode)))
                .mode(mode)
                .betAmount(match.getBetToken())
                .status("FINISHED")
                .playersCount(0)
                .maxPlayers(4)
                .winnerName("ID: " + match.getWinners())
                .createdAt(match.getStartTime())
                .build());
        });

        allMatches.sort((m1, m2) -> m2.getCreatedAt().compareTo(m1.getCreatedAt()));
        return allMatches;
    }

    public void deleteMatch(String id) {
        if (id.startsWith("room-")) {
            int roomId = Integer.parseInt(id.replace("room-", ""));
            roomService.deleteRoom(roomId);
        } else if (id.startsWith("match-")) {
            Long matchId = Long.parseLong(id.replace("match-", ""));
            matchHistoryRepository.deleteById(matchId);
        }
    }

    // --- TRANSACTIONS API ---
    public java.util.List<com.tienlen.be.dto.response.admin.AdminTransactionDTO> getAllTransactions() {
        java.util.List<String> allowedTypes = Arrays.asList("TOKEN_DEPOSIT", "AVATAR_PURCHASE_MATIC", "PURCHASE_NFT", "DEPOSIT", "WITHDRAW");
        return transactionRepository.findAll().stream()
            .filter(tx -> allowedTypes.contains(tx.getType()))
            .map(tx -> {
                com.tienlen.be.entity.User user = userRepository.findById(tx.getUserId()).orElse(null);
                
                String mappedType;
                if ("TOKEN_DEPOSIT".equals(tx.getType())) {
                    mappedType = "DEPOSIT";
                } else if ("AVATAR_PURCHASE_MATIC".equals(tx.getType()) || "PURCHASE_NFT".equals(tx.getType())) {
                    mappedType = "PURCHASE_NFT";
                } else {
                    mappedType = tx.getType();
                }

                double maticAmount = tx.getMaticAmount() != null ? tx.getMaticAmount() : 0.0;

                return com.tienlen.be.dto.response.admin.AdminTransactionDTO.builder()
                    .id("tx-" + tx.getId())
                    .txHash(tx.getTxHash() != null ? tx.getTxHash() : "")
                    .walletAddress(tx.getWalletAddress() != null ? tx.getWalletAddress() : "")
                    .amount(maticAmount)
                    .type(mappedType)
                    .status(tx.getStatus())
                    .userName(user != null ? user.getName() : "Unknown")
                    .createdAt(tx.getCreatedAt())
                    .build();
            }).sorted((t1, t2) -> t2.getCreatedAt().compareTo(t1.getCreatedAt()))
              .collect(java.util.stream.Collectors.toList());
    }

    public com.tienlen.be.dto.response.admin.AdminTransactionDTO updateTransaction(String id, com.tienlen.be.dto.response.admin.AdminTransactionDTO dto) {
        Long txId = Long.parseLong(id.replace("tx-", ""));
        com.tienlen.be.entity.Transaction tx = transactionRepository.findById(txId).orElseThrow();
        if (dto.getStatus() != null) tx.setStatus(dto.getStatus());
        transactionRepository.save(tx);
        return dto;
    }

    public void deleteTransaction(String id) {
        Long txId = Long.parseLong(id.replace("tx-", ""));
        transactionRepository.deleteById(txId);
    }
}
