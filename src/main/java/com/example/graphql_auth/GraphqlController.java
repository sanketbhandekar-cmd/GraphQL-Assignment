package com.example.graphql_auth;

import graphql.GraphQLError;
import graphql.GraphqlErrorBuilder;
import graphql.schema.DataFetchingEnvironment;
import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.ContextValue;
import org.springframework.graphql.data.method.annotation.GraphQlExceptionHandler;
import org.springframework.graphql.data.method.annotation.MutationMapping;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.graphql.execution.ErrorType;
import org.springframework.stereotype.Controller;

@Controller
public class GraphqlController {

    private final AuthService authService;
    private final ProfileService profileService;

    public GraphqlController(AuthService authService, ProfileService profileService) {
        this.authService = authService;
        this.profileService = profileService;
    }

    // Matches: login(username: String!, password: String!): AuthResponse!
    @MutationMapping
    public AuthResponse login(@Argument String username, @Argument String password) {
        String token = authService.login(username, password);
        if (token == null) {
            throw new UnauthorizedException("Invalid username or password");
        }
        return new AuthResponse(token, username);
    }

    // Matches: profile: UserProfile! (cached via ProfileService)
    @QueryMapping
    public ProfileService.UserProfile profile(@ContextValue(required = false) String username) {
        requireAuth(username);
        profileService.recordRequest();
        return profileService.getProfile(username);
    }

    // Matches: secretMessage: String!
    @QueryMapping
    public String secretMessage(@ContextValue(required = false) String username) {
        requireAuth(username);
        return "Hello " + username + ", this is protected GraphQL data!";
    }

    // Matches: cacheStats: CacheStats!
    @QueryMapping
    public ProfileService.CacheStats cacheStats(@ContextValue(required = false) String username) {
        requireAuth(username);
        return profileService.getCacheStats();
    }

    private void requireAuth(String username) {
        if (username == null) {
            throw new UnauthorizedException("Unauthorized: please login and pass a valid Bearer token");
        }
    }

    // Converts UnauthorizedException into a clean GraphQL UNAUTHORIZED error
    @GraphQlExceptionHandler
    public GraphQLError handleUnauthorized(UnauthorizedException ex, DataFetchingEnvironment env) {
        return GraphqlErrorBuilder.newError(env)
                .errorType(ErrorType.UNAUTHORIZED)
                .message(ex.getMessage())
                .build();
    }

    public record AuthResponse(String token, String username) {
    }

    public static class UnauthorizedException extends RuntimeException {
        public UnauthorizedException(String message) {
            super(message);
        }
    }
}