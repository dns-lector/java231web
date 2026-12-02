package step.learning.java231web.filters;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.sql.SQLException;
import step.learning.java231web.data.dao.UserDao;

/**
 * Фільтр перевірки авторизації
 * @author Lector
 */

// @WebFilter("/*")  // анотації спрощують реєстрацію фільтрів, але
// !! не дозволяють регулювати їх порядок
// тоді як web.xml чи IoC дозволяють

// через ІоС анотацію змінено
@Singleton
public class AuthFilter implements Filter {
    private final UserDao userDao;

    @Inject
    public AuthFilter(UserDao userDao) {
        this.userDao = userDao;
    }

    @Override
    public void doFilter(ServletRequest sr, ServletResponse sr1, FilterChain fc) throws IOException, ServletException {
        HttpServletRequest req = (HttpServletRequest) sr;
        String authHeader = req.getHeader("Authorization");
        if(authHeader != null) {
            String authScheme = "Bearer ";
            if(authHeader.startsWith(authScheme)) {
                String token = authHeader.substring(authScheme.length());
                try {
                    sr.setAttribute("auth", userDao.authorize(token));    
                }
                catch(SQLException ignored){}
            }      
        }
        fc.doFilter(sr, sr1);
    }
    
}
/*
Д.З. Додати фільтр-логер, який виводитиме на консоль
всі запити, що надходять: дата-час, адреса запиту
Зареєструвати через web.xml
До звіту додати скріншоти консолі
*/