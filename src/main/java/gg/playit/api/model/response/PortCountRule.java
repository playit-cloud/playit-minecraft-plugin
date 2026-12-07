package gg.playit.api.model.response;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;

import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "type")
@JsonSubTypes({
    @JsonSubTypes.Type(value = PortCountRule.Fixed.class, name = "fixed"),
    @JsonSubTypes.Type(value = PortCountRule.Range.class, name = "range"),
    @JsonSubTypes.Type(value = PortCountRule.Options.class, name = "options"),
    @JsonSubTypes.Type(value = PortCountRule.Any.class, name = "any")
})
public sealed interface PortCountRule permits PortCountRule.Fixed, PortCountRule.Range, PortCountRule.Options, PortCountRule.Any {
    @JsonIgnoreProperties(ignoreUnknown = true)
    record Fixed(int details) implements PortCountRule {}
    @JsonIgnoreProperties(ignoreUnknown = true)
    record Range(AgentTunnelTypeSupportedPorts details) implements PortCountRule {}
    @JsonIgnoreProperties(ignoreUnknown = true)
    record Options(List<Integer> details) implements PortCountRule {}
    @JsonIgnoreProperties(ignoreUnknown = true)
    record Any() implements PortCountRule {}
}
