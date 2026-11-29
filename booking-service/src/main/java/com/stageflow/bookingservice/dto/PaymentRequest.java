package com.stageflow.bookingservice.dto;

/**
 * Body for POST /api/bookings/{id}/pay (test mode).
 *   Card: {"method":"CARD","cardNumber":"4242 4242 4242 4242","expiry":"12/30","cvc":"123","cardholder":"Priya"}
 *   UPI:  {"method":"UPI","upiId":"success@upi"}
 */
public class PaymentRequest {

    private String method;
    private String cardNumber;
    private String expiry;
    private String cvc;
    private String cardholder;
    private String upiId;

    public String getMethod() { return method; }
    public void setMethod(String method) { this.method = method; }
    public String getCardNumber() { return cardNumber; }
    public void setCardNumber(String cardNumber) { this.cardNumber = cardNumber; }
    public String getExpiry() { return expiry; }
    public void setExpiry(String expiry) { this.expiry = expiry; }
    public String getCvc() { return cvc; }
    public void setCvc(String cvc) { this.cvc = cvc; }
    public String getCardholder() { return cardholder; }
    public void setCardholder(String cardholder) { this.cardholder = cardholder; }
    public String getUpiId() { return upiId; }
    public void setUpiId(String upiId) { this.upiId = upiId; }
}
