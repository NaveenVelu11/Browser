package com.naveen.browser.model;

/**
 * Represents an encrypted Autofill profile (Email, Phone, Address, or Payment Card).
 */
public class AutofillProfile {
    public static final String TYPE_CONTACT = "contact";
    public static final String TYPE_ADDRESS = "address";
    public static final String TYPE_CARD = "card";

    private final String id;
    private final String type;
    private final String label;
    private final String fullName;
    private final String email;
    private final String phone;
    private final String addressLine;
    private final String city;
    private final String postalCode;
    private final String country;
    private final String cardNumber;
    private final String cardExpiry;

    public AutofillProfile(String id, String type, String label, String fullName, String email,
                           String phone, String addressLine, String city, String postalCode,
                           String country, String cardNumber, String cardExpiry) {
        this.id = id;
        this.type = type;
        this.label = label;
        this.fullName = fullName;
        this.email = email;
        this.phone = phone;
        this.addressLine = addressLine;
        this.city = city;
        this.postalCode = postalCode;
        this.country = country;
        this.cardNumber = cardNumber;
        this.cardExpiry = cardExpiry;
    }

    public String getId() { return id; }
    public String getType() { return type; }
    public String getLabel() { return label; }
    public String getFullName() { return fullName; }
    public String getEmail() { return email; }
    public String getPhone() { return phone; }
    public String getAddressLine() { return addressLine; }
    public String getCity() { return city; }
    public String getPostalCode() { return postalCode; }
    public String getCountry() { return country; }
    public String getCardNumber() { return cardNumber; }
    public String getCardExpiry() { return cardExpiry; }
}
