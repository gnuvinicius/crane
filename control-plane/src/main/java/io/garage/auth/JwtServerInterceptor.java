package io.garage.auth;

import io.garage.enums.UserRoleEnum;
import io.grpc.*;
import io.smallrye.jwt.auth.principal.JWTParser;
import io.smallrye.jwt.auth.principal.ParseException;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.eclipse.microprofile.jwt.JsonWebToken;

import java.util.ArrayList;

@ApplicationScoped
public class JwtServerInterceptor implements ServerInterceptor {

    public static final Context.Key<ApplyContext> APPLY_CONTEXT_KEY =
            Context.key("apply-context");

    private static final Metadata.Key<String> AUTH_HEADER =
            Metadata.Key.of("authorization", Metadata.ASCII_STRING_MARSHALLER);

    @Inject
    JWTParser jwtParser;

    @Override
    public <ReqT, RespT> ServerCall.Listener<ReqT> interceptCall(
            ServerCall<ReqT, RespT> call,
            Metadata headers,
            ServerCallHandler<ReqT, RespT> next) {

        String fullMethodName = call.getMethodDescriptor().getFullMethodName();

        if (fullMethodName.equals("garage.auth.UserService/Login")) {
            return next.startCall(call, headers);
        }

        String authHeader = headers.get(AUTH_HEADER);
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            call.close(Status.UNAUTHENTICATED.withDescription("Token de autenticação ausente ou inválido"), headers);
            return new ServerCall.Listener<>() {
            };
        }

        String token = authHeader.substring(7);
        try {
            JsonWebToken jwt = jwtParser.parse(token);

            ApplyContext context = buildContext(jwt);

            Context grpcContext = Context.current().withValue(APPLY_CONTEXT_KEY, context);
            return Contexts.interceptCall(grpcContext, call, headers, next);
        } catch (ParseException e) {
            call.close(Status.UNAUTHENTICATED.withDescription("Assinatura de token inválida ou expirada"), headers);
            return new ServerCall.Listener<>() {
            };
        }
    }

    private ApplyContext buildContext(JsonWebToken jwt) {
        if (jwt == null || jwt.getSubject() == null) {
            throw Status.UNAUTHENTICATED
                    .withDescription("Invalid JWT token")
                    .asRuntimeException();
        }

        UserRoleEnum role = jwt.getGroups().contains("ADMIN")
                ? UserRoleEnum.ADMIN
                : UserRoleEnum.DEVELOPER;

        return new ApplyContext(
                Long.valueOf(jwt.getSubject()),
                jwt.getName(),
                role,
                new ArrayList<>(),
                new ArrayList<>()
        );
    }
}
