package com.demo.telemetry;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Nominatim Reverse Geocoding API 응답 DTO.
 * https://nominatim.openstreetmap.org/reverse?format=jsonv2&lat=...&lon=...
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class NominatimResponse {

    @JsonProperty("display_name")
    private String displayName;

    private Address address;

    public String  getDisplayName() { return displayName; }
    public Address getAddress()     { return address; }

    public void setDisplayName(String v) { this.displayName = v; }
    public void setAddress(Address v)    { this.address = v; }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Address {

        private String country;
        private String state;
        private String city;
        private String town;
        private String village;
        private String suburb;
        private String neighbourhood;
        private String road;

        @JsonProperty("house_number")
        private String houseNumber;

        public String getCountry()       { return country; }
        public String getState()         { return state; }
        public String getCity()          { return city; }
        public String getTown()          { return town; }
        public String getVillage()       { return village; }
        public String getSuburb()        { return suburb; }
        public String getNeighbourhood() { return neighbourhood; }
        public String getRoad()          { return road; }
        public String getHouseNumber()   { return houseNumber; }

        public void setCountry(String v)       { this.country = v; }
        public void setState(String v)         { this.state = v; }
        public void setCity(String v)          { this.city = v; }
        public void setTown(String v)          { this.town = v; }
        public void setVillage(String v)       { this.village = v; }
        public void setSuburb(String v)        { this.suburb = v; }
        public void setNeighbourhood(String v) { this.neighbourhood = v; }
        public void setRoad(String v)          { this.road = v; }
        public void setHouseNumber(String v)   { this.houseNumber = v; }
    }
}
