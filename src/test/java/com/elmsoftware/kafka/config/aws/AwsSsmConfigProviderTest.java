package com.elmsoftware.kafka.config.aws;

import org.apache.kafka.common.config.ConfigData;
import org.apache.kafka.common.config.ConfigException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import software.amazon.awssdk.services.ssm.SsmClient;
import software.amazon.awssdk.services.ssm.model.GetParametersByPathRequest;
import software.amazon.awssdk.services.ssm.model.GetParametersByPathResponse;
import software.amazon.awssdk.services.ssm.model.Parameter;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.mockito.MockitoAnnotations.openMocks;

public class AwsSsmConfigProviderTest {

  private AwsSsmConfigProvider ssmConfigProvider;

  @Mock
  private SsmClient ssmClient;

  @Captor
  private ArgumentCaptor<GetParametersByPathRequest> parameterCaptor;

  private final Map<String, String> config = new HashMap<>();

  @BeforeEach
  public void setup() {
    config.put("environment", "unit-test");
    try (final AutoCloseable ignored = openMocks(this)) {
      ssmConfigProvider = new AwsSsmConfigProvider();
      ssmConfigProvider.setSsmClient(ssmClient);
      ssmConfigProvider.configure(config);
    } catch (final Exception e) {
      throw new RuntimeException(e);
    }
  }

  @Test
  public void should_return_empty_data_if_no_parameters_found() {

    final List<String> expected = Arrays.asList(
      "/unit-test/",
      "/unit-test/path/"
    );

    // just return empty objects here
    when(ssmClient.getParametersByPath(any(GetParametersByPathRequest.class)))
      .thenReturn(GetParametersByPathResponse.builder().build());

    final ConfigData actual = ssmConfigProvider.get("path");
    assertTrue(actual.data().isEmpty());

    verify(ssmClient, times(expected.size())).getParametersByPath(parameterCaptor.capture());
    final List<GetParametersByPathRequest> allValues = parameterCaptor.getAllValues();
    assertEquals(expected.size(), allValues.size());
    for (int i = 0; i < allValues.size(); i++) {
      final GetParametersByPathRequest value = allValues.get(i);
      assertEquals(expected.get(i), value.path());
    }

  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = {"  "})
  public void should_fail_configure_without_environment_when_prefix_enabled(final String env) {

    final Map<String, String> badConfig = new HashMap<>();
    badConfig.put("environment", env);

    final AwsSsmConfigProvider provider = new AwsSsmConfigProvider();
    provider.setSsmClient(ssmClient);
    final ConfigException e = assertThrows(ConfigException.class, () -> provider.configure(badConfig));
    assertTrue(e.getMessage().contains("'environment' is required"), e.getMessage());

  }

  @Test
  public void should_allow_missing_environment_when_prefix_disabled() {

    final AwsSsmConfigProvider provider = new AwsSsmConfigProvider();
    provider.setSsmClient(ssmClient);
    provider.configure(Map.of("addEnvironmentPrefix", "false"));

    when(ssmClient.getParametersByPath(any(GetParametersByPathRequest.class)))
      .thenReturn(GetParametersByPathResponse.builder().build());
    provider.get("path");

    verify(ssmClient).getParametersByPath(parameterCaptor.capture());
    assertEquals("/path/", parameterCaptor.getValue().path());

  }

  @Test
  public void should_create_default_ssm_client() {

    System.setProperty("aws.region", "us-east-1");
    try (final AwsSsmConfigProvider provider = new AwsSsmConfigProvider()) {
      provider.configure(config);
      assertNotNull(provider.getSsmClient());
      assertNotNull(provider.getEnvironment());
    } finally {
      System.clearProperty("aws.region");
    }

  }

  @Test
  public void should_get_value() {

    final List<String> expected = Arrays.asList(
      "/unit-test/",
      "/unit-test/path/"
    );
    final String paramName = "key";
    final String paramValue = "snapped the frame";

    final GetParametersByPathResponse envValues = GetParametersByPathResponse.builder().build();
    final GetParametersByPathResponse response = GetParametersByPathResponse.builder()
      .parameters(
        Parameter.builder()
          .name(paramName)
          .value(paramValue)
          .build()
      )
      .build();

    when(ssmClient.getParametersByPath(any(GetParametersByPathRequest.class)))
      .thenReturn(envValues, response);

    final Set<String> foo = new HashSet<>();
    foo.add(paramName);

    final ConfigData actual = ssmConfigProvider.get("path", foo);

    verify(ssmClient, times(expected.size())).getParametersByPath(parameterCaptor.capture());
    final List<GetParametersByPathRequest> allValues = parameterCaptor.getAllValues();
    assertEquals(expected.size(), allValues.size());
    for (int i = 0; i < allValues.size(); i++) {
      final GetParametersByPathRequest value = allValues.get(i);
      assertEquals(expected.get(i), value.path());
    }
    Map<String, String> exxpected = new HashMap<>();
    exxpected.put(paramName, paramValue);
    assertEquals(new ConfigData(exxpected).data(), actual.data());

  }

	@Test
	public void should_get_value_without_environment() {

		final var expected = List.of(
			"/path/"
		);

		final var paramName = "key";
		final var paramValue = "snapped the frame";

		// reconfigure the provided to NOT include environment
		final var newConfig = new HashMap<>(config);
		newConfig.put("addEnvironmentPrefix","false");
		ssmConfigProvider.configure(newConfig);

        final var response = GetParametersByPathResponse.builder()
            .parameters(
                Parameter.builder()
                    .name(paramName)
                    .value(paramValue)
                    .build()
            )
            .build();

		when(ssmClient.getParametersByPath(any(GetParametersByPathRequest.class)))
			.thenReturn(response);

		final var actual = ssmConfigProvider.get("path", Set.of(paramName));

		verify(ssmClient, times(expected.size())).getParametersByPath(parameterCaptor.capture());
		final var allValues = parameterCaptor.getAllValues();
		assertEquals(expected.size(), allValues.size());
		for (int i = 0; i < allValues.size(); i++) {
			final var value = allValues.get(i);
			assertEquals(expected.get(i), value.path());
		}

		assertEquals(new ConfigData(Map.of(paramName, paramValue)).data(), actual.data());

	}


}
