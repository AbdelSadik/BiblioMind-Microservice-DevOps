package com.bibliomind.review.client;

import com.bibliomind.review.dto.LoanCheckResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient(name = RemoteServices.LOAN_SERVICE)
public interface LoanClient {

    // Vérification : l'adhérent a-t-il déjà emprunté ce livre ? (quel que soit le statut)
    @GetMapping("/loans/check")
    LoanCheckResponse checkLoan(@RequestParam("userId") Long userId,
                                @RequestParam("bookId") Long bookId);
}
