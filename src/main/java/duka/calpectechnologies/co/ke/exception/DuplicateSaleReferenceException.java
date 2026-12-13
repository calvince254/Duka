package duka.calpectechnologies.co.ke.exception;

public class DuplicateSaleReferenceException extends RuntimeException {

    private final String referenceNumber;

    public DuplicateSaleReferenceException(String referenceNumber) {
        super("A sale with this reference was already recorded");
        this.referenceNumber = referenceNumber;
    }

    public String getReferenceNumber() {
        return referenceNumber;
    }
}
