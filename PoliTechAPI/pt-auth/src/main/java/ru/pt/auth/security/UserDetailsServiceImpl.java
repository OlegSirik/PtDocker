package ru.pt.auth.security;

import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.pt.api.dto.exception.ForbiddenException;
import ru.pt.auth.entity.AccountLoginEntity;
import ru.pt.auth.entity.AccountTokenEntity;
import ru.pt.auth.repository.AccountLoginRepository;
import ru.pt.auth.repository.AccountTokenRepository;
import ru.pt.auth.repository.LoginRepository;
import ru.pt.auth.security.context.RequestContext;
import ru.pt.auth.service.ClientService;

import ru.pt.auth.repository.AccountRepository;
import ru.pt.auth.entity.AccountEntity;

/**
 * Реализация UserDetailsService для Spring Security.
 * Загружает пользователя по логину из базы данных.
 */
@Service
@Transactional(readOnly = true)
public class UserDetailsServiceImpl implements UserDetailsService {

    private final AccountTokenRepository accountTokenRepository;

    private final LoginRepository loginRepository;
    private final AccountLoginRepository accountLoginRepository;
    private final AccountRepository accountRepository;
    private final ClientService clientService;
    private final RequestContext requestContext;
    
    public UserDetailsServiceImpl(LoginRepository loginRepository,
                                  AccountLoginRepository accountLoginRepository,
                                  AccountRepository accountRepository,
                                  ClientService clientService,
                                  RequestContext requestContext, AccountTokenRepository accountTokenRepository) {
        this.loginRepository = loginRepository;
        this.accountLoginRepository = accountLoginRepository;
        this.accountRepository = accountRepository;
        this.clientService = clientService;
        this.requestContext = requestContext;
        this.accountTokenRepository = accountTokenRepository;
    }


    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        //username это acc_account.id 
        // id анонимной учетки с правами

        Long accountId = Long.parseLong(username);
        String tenantCode = requestContext.getTenant();
        // tenant если есть то он уже проверен.
        if (tenantCode == null || tenantCode.isEmpty()) {
            throw new IllegalStateException("TenantContext not set");
        }

        String authClientId = requestContext.getClient();
        if (authClientId == null || authClientId.isEmpty()) {
            throw new IllegalStateException("ClientContext not set");
        }

        String login = requestContext.getLogin();
        AccountLoginEntity accountLoginEntity = null;
        AccountTokenEntity accountTokenEntity = null;

        if (login != null && !login.isEmpty()) {
            accountLoginEntity = accountLoginRepository.findByAll4Fields(tenantCode, authClientId, login, accountId)
                    .or(() -> accountLoginRepository.findByUserLoginAndAccountId(login, accountId))
                    .orElseThrow(() -> new UsernameNotFoundException("AccountLogin not found with id: " + accountId));
        } else {
            // API key auth: no login, resolve by tenant + client + account
            accountTokenEntity = accountTokenRepository.findByAll4Fields(tenantCode, authClientId, accountId)
                    .orElseThrow(() -> new UsernameNotFoundException("AccountToken not found for account id: " + accountId));
        }
        requestContext.setAccount(accountId);

        String identityTenant = accountLoginEntity != null && accountLoginEntity.getTenant() != null
                ? accountLoginEntity.getTenant().getCode()
                : tenantCode;

        Long actingAccountId = null;

        AccountEntity accountEntity = accountRepository.findByTenantCodeAndId(identityTenant, accountId)
            .orElseThrow(() -> new UsernameNotFoundException("Account not found with id: " + accountId));

        switch (accountEntity.getNodeType()) {
            case SUB: // Для саба данные от родителя
                actingAccountId = accountEntity.getParent() != null
                    ? accountEntity.getParent().getId()
                    : accountEntity.getId();
                break;
            case ACCOUNT:  // Только свой узел 
                actingAccountId = accountEntity.getId();
                break;
            case SYS_ADMIN:
                //ToDO Если сис админ имперсонировался то нужно подменить account
            case TNT_ADMIN:
            case PRODUCT_ADMIN:
                    // От узла - тенант 
                AccountEntity tenantAccount = accountRepository.findByTenantId(accountEntity.getTenant().getId())
                    .orElseThrow(() -> new UsernameNotFoundException("Tenant account not found for tenant: " + tenantCode));
                actingAccountId = tenantAccount.getId();
                break;
             case GROUP_ADMIN:  
                // Родитель - это группа или клиент
                actingAccountId = accountEntity.getParent() != null
                    ? accountEntity.getParent().getId()
                    : accountEntity.getId();
                break;
            case GROUP:
            case CLIENT:
            case TENANT:
                // Это технические узлы. Под ними работать нельзя
                throw new ForbiddenException("Недопустимый тип узла для авторизации");
            default:
                throw new ForbiddenException("Недопустимый тип узла для авторизации");
        }

        AccountEntity actingAccountEntity = accountRepository.findByTenantCodeAndId(identityTenant, actingAccountId)
            .orElseThrow(() -> new UsernameNotFoundException("Account not found with id: " + accountId));

        // Создаем UserDetails без пароля (JWT авторизация)
        UserDetails userDetails = null;
        if (accountLoginEntity != null) {
            userDetails = UserDetailsImpl.build(accountLoginEntity, actingAccountEntity);
        } 
        if (accountTokenEntity != null) {
            userDetails = UserDetailsImpl.build(accountTokenEntity, accountEntity, actingAccountEntity);
        } 

        return userDetails;
    }

    public UserDetailsImpl impersonateSysAdmin(UserDetailsImpl user, String newTenant) {
        if ("SYS_ADMIN".equals(user.getUserRole())) {
            
            if (newTenant != null && !newTenant.isEmpty()) {
                AccountEntity tenantAccount = accountRepository.findTenantAccount(newTenant)
                        .orElseThrow(() -> new UsernameNotFoundException(
                                "Tenant account not found for tenant: " + newTenant));
                user.setImpersonatedTenantCode(newTenant);
                user.setActingAccountId(tenantAccount.getId());
                if (tenantAccount.getTenant() != null) {
                    user.setTenantId(tenantAccount.getTenant().getId());
                }
            }
        }
        return user;
    }
}
